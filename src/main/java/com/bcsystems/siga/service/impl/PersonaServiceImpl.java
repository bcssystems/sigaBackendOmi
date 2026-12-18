package com.bcsystems.siga.service.impl;

import com.bcsystems.siga.domain.Permiso;
import com.bcsystems.siga.domain.PermisoAdicional;
import com.bcsystems.siga.domain.Persona;
import com.bcsystems.siga.domain.Rol;
import com.bcsystems.siga.domain.en.AccionAuditoria;
import com.bcsystems.siga.dto.PersonaRequest;
import com.bcsystems.siga.dto.PersonaResponse;
import com.bcsystems.siga.dto.RolResponse;
import com.bcsystems.siga.exception.InvalidEntryException;
import com.bcsystems.siga.exception.NotFoundException;
import com.bcsystems.siga.repository.PermisoAdicionalRepository;
import com.bcsystems.siga.repository.TokenRepository;
import com.bcsystems.siga.repository.PermisoRepository;
import com.bcsystems.siga.repository.PersonaRepository;
import com.bcsystems.siga.repository.RolRepository;
import com.bcsystems.siga.service.AuditoriaService;
import com.bcsystems.siga.service.HorarioLaboralService;
import com.bcsystems.siga.service.PersonaService;
import com.bcsystems.siga.mail.CorreoCuentaService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
public class PersonaServiceImpl implements PersonaService {

    private final PersonaRepository personaRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditoriaService auditoriaService;
    private final RolRepository rolRepository;
    private final PermisoRepository permisoRepository;
    private final PermisoAdicionalRepository permisoAdicionalRepository;
    private final TokenRepository tokenRepository;
    private final HorarioLaboralService horarioLaboralService;
    private final CorreoCuentaService correoCuentaService;

    public PersonaServiceImpl(PersonaRepository personaRepository,
                               PasswordEncoder passwordEncoder,
                               AuditoriaService auditoriaService,
                               RolRepository rolRepository,
                               PermisoRepository permisoRepository,
                               PermisoAdicionalRepository permisoAdicionalRepository,
                               TokenRepository tokenRepository,
                               HorarioLaboralService horarioLaboralService,
                               CorreoCuentaService correoCuentaService) {
        this.personaRepository = personaRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditoriaService = auditoriaService;
        this.rolRepository = rolRepository;
        this.permisoRepository = permisoRepository;
        this.permisoAdicionalRepository = permisoAdicionalRepository;
        this.tokenRepository = tokenRepository;
        this.horarioLaboralService = horarioLaboralService;
        this.correoCuentaService = correoCuentaService;
    }

    @Override
    public Page<PersonaResponse> listar(Boolean activa, Pageable pageable) {
        if (activa != null) {
            return personaRepository.findByActiva(activa, pageable).map(this::toResponse);
        }
        return personaRepository.findAll(pageable).map(this::toResponse);
    }

    @Override
    public Page<PersonaResponse> listar(Boolean activa, String texto, Pageable pageable) {
        return personaRepository.buscar(activa, texto == null ? "" : texto.trim(), pageable).map(this::toResponse);
    }

    @Override
    public PersonaResponse obtenerPorId(Integer id) {
        return toResponse(personaRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Persona no encontrada con id: " + id)));
    }

    @Transactional
    @Override
    public PersonaResponse crear(PersonaRequest request) {
        String usuario = correoCuentaService.normalizarCorreo(request.usuario());
        if (personaRepository.existsByUsuarioIgnoreCase(usuario)) throw new InvalidEntryException("El correo ya está en uso");
        if (request.password() == null || request.password().isBlank()) throw new InvalidEntryException("La contraseña IONOS es obligatoria");

        Rol rol = rolRepository.findById(request.idRol())
                .orElseThrow(() -> new InvalidEntryException("Rol no encontrado"));

        if (!Boolean.TRUE.equals(rol.getActivo())) {
            throw new InvalidEntryException("El rol seleccionado está inactivo");
        }

        Persona persona = Persona.builder()
                .nombre(request.nombre())
                .apellido(request.apellido())
                .usuario(usuario)
                .password(request.password() != null ? passwordEncoder.encode(request.password()) : null)
                .rol(rol)
                .activa(request.activa() != null ? request.activa() : true)
                .sueldoSemanal(request.sueldoSemanal())
                .sueldoHora(BigDecimal.ZERO)
                .build();

        persona = personaRepository.save(persona);

        correoCuentaService.provisionar(persona, usuario, request.password(), obtenerUsuarioActual());

        if (request.permisosAdicionales() != null && !request.permisosAdicionales().isEmpty()) {
            guardarPermisosAdicionales(persona, request.permisosAdicionales());
        }

        String usuarioActual = obtenerUsuarioActual();
        auditoriaService.registrar("PERSONA", persona.getIdPersona(), AccionAuditoria.CREACION.name(), usuarioActual,
                "Se creó el usuario: " + persona.getUsuario());

        return toResponse(persona);
    }

    @Transactional
    @Override
    public PersonaResponse actualizar(Integer id, PersonaRequest request) {
        Persona persona = personaRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Persona no encontrada con id: " + id));

        String usuario = request.usuario() == null || request.usuario().isBlank()
                || request.usuario().trim().equalsIgnoreCase(persona.getUsuario())
                ? persona.getUsuario() : correoCuentaService.normalizarCorreo(request.usuario());
        if (personaRepository.existsByUsuarioIgnoreCaseAndIdPersonaNot(usuario, id)) {
            throw new InvalidEntryException("El usuario ya está en uso");
        }

        Rol rol = rolRepository.findById(request.idRol())
                .orElseThrow(() -> new InvalidEntryException("Rol no encontrado"));

        if (!Boolean.TRUE.equals(rol.getActivo())) {
            throw new InvalidEntryException("El rol seleccionado está inactivo");
        }

        boolean securityChanged = !persona.getUsuario().equalsIgnoreCase(usuario)
                || !persona.getRol().getIdRol().equals(request.idRol())
                || (request.activa() != null && !request.activa().equals(persona.getActiva()))
                || (request.password() != null && !request.password().isBlank());

        boolean accountExists = correoCuentaService.tieneCuenta(id);
        boolean accountDataChanged = !persona.getUsuario().equalsIgnoreCase(usuario)
                || (request.password() != null && !request.password().isBlank());
        if (accountDataChanged && (request.password() == null || request.password().isBlank())) {
            throw new InvalidEntryException("Para cambiar el correo debes proporcionar la contraseña IONOS");
        }
        if (!accountExists && request.password() != null && !request.password().isBlank()) {
            usuario = correoCuentaService.normalizarCorreo(usuario);
        }

        persona.setNombre(request.nombre());
        persona.setApellido(request.apellido());
        persona.setUsuario(usuario);
        persona.setRol(rol);
        if (request.password() != null && !request.password().isBlank()) {
            persona.setPassword(passwordEncoder.encode(request.password()));
        }
        if (request.activa() != null) persona.setActiva(request.activa());
        if (request.sueldoSemanal() != null) persona.setSueldoSemanal(request.sueldoSemanal());
        horarioLaboralService.recalcularAsignado(persona);

        personaRepository.save(persona);
        if (request.password() != null && !request.password().isBlank()) {
            correoCuentaService.provisionar(persona, usuario, request.password(), obtenerUsuarioActual());
        }
        if (securityChanged) tokenRepository.revokeAllByPersonaId(persona.getIdPersona());

        permisoAdicionalRepository.deleteByPersonaIdPersona(id);
        if (request.permisosAdicionales() != null && !request.permisosAdicionales().isEmpty()) {
            guardarPermisosAdicionales(persona, request.permisosAdicionales());
        }

        String usuarioActual = obtenerUsuarioActual();
        auditoriaService.registrar("PERSONA", id, AccionAuditoria.ACTUALIZACION.name(), usuarioActual,
                "Se actualizó el usuario: " + persona.getUsuario());

        return toResponse(persona);
    }

    @Transactional
    @Override
    public void eliminar(Integer id) {
        Persona persona = personaRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Persona no encontrada con id: " + id));
        persona.setActiva(false);
        personaRepository.save(persona);

        String usuario = obtenerUsuarioActual();
        auditoriaService.registrar("PERSONA", id, AccionAuditoria.ELIMINACION.name(), usuario,
                "Se eliminó el usuario: " + persona.getUsuario());
    }

    private void guardarPermisosAdicionales(Persona persona, List<Integer> permisosIds) {
        List<Permiso> permisos = permisoRepository.findAllById(permisosIds);
        for (Permiso permiso : permisos) {
            PermisoAdicional pa = PermisoAdicional.builder()
                    .persona(persona)
                    .permiso(permiso)
                    .build();
            permisoAdicionalRepository.save(pa);
        }
    }

    private String obtenerUsuarioActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null ? auth.getName() : "SISTEMA";
    }

    private PersonaResponse toResponse(Persona p) {
        List<String> rolPermisos = p.getRol().getPermisos().stream()
                .map(Permiso::getClave)
                .sorted()
                .collect(Collectors.toList());
        RolResponse rolResponse = new RolResponse(
                p.getRol().getIdRol(),
                p.getRol().getNombre(),
                p.getRol().getDescripcion(),
                p.getRol().getEsSistema(),
                p.getRol().getActivo(),
                rolPermisos
        );

        List<Integer> permisosAdicionales = new ArrayList<>();
        if (p.getPermisosAdicionales() != null) {
            permisosAdicionales = p.getPermisosAdicionales().stream()
                    .map(pa -> pa.getPermiso().getIdPermiso())
                    .collect(Collectors.toList());
        }

        return new PersonaResponse(p.getIdPersona(), p.getNombre(), p.getApellido(),
                 p.getUsuario(), rolResponse, p.getActiva(), p.getFechaRegistro(), permisosAdicionales,
                p.getSueldoSemanal(), p.getSueldoHora());
    }

    private String generarUsuario(String nombre, String apellido) {
        String primerNombre = normalizarUsuario(primerToken(nombre));
        String primerApellido = normalizarUsuario(primerToken(apellido));
        if (primerNombre.isBlank() || primerApellido.isBlank()) {
            throw new InvalidEntryException("No se pudo generar el usuario con el nombre y apellido proporcionados");
        }
        return primerNombre.substring(0, 1) + primerApellido;
    }

    private String usuarioDisponible(String base) {
        String usuario = base;
        int consecutivo = 2;
        while (personaRepository.existsByUsuarioIgnoreCase(usuario)) {
            usuario = base + consecutivo++;
        }
        return usuario;
    }

    private String primerToken(String value) {
        return value == null ? "" : value.trim().split("\\s+")[0];
    }

    private String normalizarUsuario(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^a-zA-Z0-9]", "")
                .toLowerCase(Locale.ROOT);
    }
}
