package com.bcsystems.siga.service;

import com.bcsystems.siga.domain.*;
import com.bcsystems.siga.domain.en.*;
import com.bcsystems.siga.dto.*;
import com.bcsystems.siga.exception.InvalidEntryException;
import com.bcsystems.siga.exception.NotFoundException;
import com.bcsystems.siga.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class RhService {
    private final AreaOrganizacionalRepository areas;
    private final PuestoRepository puestos;
    private final PersonaOrganizacionRepository organizacion;
    private final PersonaRepository personas;
    private final RolRepository roles;
    private final FlujoAprobacionRepository flujos;
    private final SolicitudRhRepository solicitudes;
    private final SolicitudAprobacionRepository aprobaciones;
    private final HoraExtraRepository horasExtras;
    private final AuditoriaService auditoria;

    public RhService(AreaOrganizacionalRepository areas, PuestoRepository puestos,
                     PersonaOrganizacionRepository organizacion, PersonaRepository personas,
                     RolRepository roles, FlujoAprobacionRepository flujos,
                     SolicitudRhRepository solicitudes, SolicitudAprobacionRepository aprobaciones,
                     HoraExtraRepository horasExtras, AuditoriaService auditoria) {
        this.areas = areas; this.puestos = puestos; this.organizacion = organizacion; this.personas = personas;
        this.roles = roles; this.flujos = flujos; this.solicitudes = solicitudes; this.aprobaciones = aprobaciones;
        this.horasExtras = horasExtras; this.auditoria = auditoria;
    }

    public List<AreaOrganizacionalResponse> listarAreas() {
        return listarAreas(false);
    }

    public List<AreaOrganizacionalResponse> listarAreas(boolean todas) {
        return (todas ? areas.findAllByOrderByNombreAsc() : areas.findByActivoTrueOrderByNombreAsc()).stream().map(this::areaResponse).toList();
    }

    @Transactional
    public AreaOrganizacionalResponse guardarArea(Integer id, AreaOrganizacionalRequest request) {
        if (request.nombre() == null || request.nombre().isBlank()) throw new InvalidEntryException("El nombre del área es obligatorio");
        AreaOrganizacional area = id == null ? new AreaOrganizacional() : areas.findById(id).orElseThrow(() -> new NotFoundException("Área no encontrada"));
        area.setNombre(request.nombre().trim()); area.setCodigo(blankToNull(request.codigo())); area.setDescripcion(blankToNull(request.descripcion()));
        area.setActivo(request.activo() == null || request.activo());
        area.setAreaPadre(request.areaPadreId() == null ? null : areas.findById(request.areaPadreId()).orElseThrow(() -> new NotFoundException("Área padre no encontrada")));
        area.setResponsable(request.responsableId() == null ? null : persona(request.responsableId()));
        area = areas.save(area);
        auditar("AREA_ORGANIZACIONAL", area.getIdArea(), id == null ? AccionAuditoria.CREACION.name() : AccionAuditoria.ACTUALIZACION.name(), "Área guardada: " + area.getNombre());
        return areaResponse(area);
    }

    @Transactional
    public void eliminarArea(Integer id) {
        AreaOrganizacional area = areas.findById(id).orElseThrow(() -> new NotFoundException("Área no encontrada"));
        area.setActivo(false); areas.save(area); auditar("AREA_ORGANIZACIONAL", id, AccionAuditoria.ELIMINACION.name(), "Área desactivada: " + area.getNombre());
    }

    @Transactional
    public void reactivarArea(Integer id) {
        AreaOrganizacional area = areas.findById(id).orElseThrow(() -> new NotFoundException("Área no encontrada"));
        area.setActivo(true); areas.save(area);
    }

    public List<PuestoResponse> listarPuestos() { return listarPuestos(false); }
    public List<PuestoResponse> listarPuestos(boolean todas) { return (todas ? puestos.findAllByOrderByNombreAsc() : puestos.findByActivoTrueOrderByNombreAsc()).stream().map(this::puestoResponse).toList(); }

    @Transactional
    public PuestoResponse guardarPuesto(Integer id, PuestoRequest request) {
        if (request.nombre() == null || request.nombre().isBlank()) throw new InvalidEntryException("El nombre del puesto es obligatorio");
        if (request.areaId() == null) throw new InvalidEntryException("Cada puesto debe pertenecer a un área");
        Puesto puesto = id == null ? new Puesto() : puestos.findById(id).orElseThrow(() -> new NotFoundException("Puesto no encontrado"));
        AreaOrganizacional area = areas.findById(request.areaId()).orElseThrow(() -> new NotFoundException("Área no encontrada"));
        puesto.setNombre(request.nombre().trim()); puesto.setDescripcion(blankToNull(request.descripcion())); puesto.setArea(area); puesto.setActivo(request.activo() == null || request.activo());
        puesto = puestos.save(puesto); return puestoResponse(puesto);
    }

    @Transactional
    public void eliminarPuesto(Integer id) {
        Puesto puesto = puestos.findById(id).orElseThrow(() -> new NotFoundException("Puesto no encontrado"));
        puesto.setActivo(false);
        puestos.save(puesto);
    }

    @Transactional
    public void reactivarPuesto(Integer id) {
        Puesto puesto = puestos.findById(id).orElseThrow(() -> new NotFoundException("Puesto no encontrado"));
        puesto.setActivo(true); puestos.save(puesto);
    }

    public List<OrganizacionPersonaResponse> listarOrganizacion() {
        return organizacion.findByActivoTrueOrderByPersonaNombreAsc().stream().map(this::organizacionResponse).toList();
    }

    @Transactional
    public OrganizacionPersonaResponse asignarOrganizacion(OrganizacionPersonaRequest request) {
        Persona persona = persona(request.personaId());
        PersonaOrganizacion registro = organizacion.findByPersonaIdPersona(persona.getIdPersona()).orElseGet(PersonaOrganizacion::new);
        registro.setPersona(persona);
        AreaOrganizacional area = request.areaId() == null ? null : areas.findById(request.areaId()).orElseThrow(() -> new NotFoundException("Área no encontrada"));
        Puesto puesto = request.puestoId() == null ? null : puestos.findById(request.puestoId()).orElseThrow(() -> new NotFoundException("Puesto no encontrado"));
        if (puesto != null && (area == null || puesto.getArea() == null || !puesto.getArea().getIdArea().equals(area.getIdArea()))) {
            throw new InvalidEntryException("El puesto seleccionado no pertenece al área indicada");
        }
        registro.setArea(area);
        registro.setPuesto(puesto);
        registro.setFechaIngreso(request.fechaIngreso()); registro.setActivo(request.activo() == null || request.activo());
        return organizacionResponse(organizacion.save(registro));
    }

    @Transactional
    public void eliminarOrganizacion(Integer personaId) {
        PersonaOrganizacion registro = organizacion.findByPersonaIdPersona(personaId)
                .orElseThrow(() -> new NotFoundException("Asignación organizacional no encontrada"));
        registro.setActivo(false);
        organizacion.save(registro);
    }

    public List<FlujoAprobacionResponse> listarFlujos() { return flujos.findAll().stream().sorted(Comparator.comparing(FlujoAprobacion::getNombre)).map(this::flujoResponse).toList(); }

    @Transactional
    public FlujoAprobacionResponse guardarFlujo(Integer id, FlujoAprobacionRequest request) {
        if (request.codigo() == null || request.codigo().isBlank() || request.nombre() == null || request.nombre().isBlank() || request.tipoSolicitud() == null || request.tipoSolicitud().isBlank()) throw new InvalidEntryException("Código, nombre y tipo del flujo son obligatorios");
        TipoSolicitudRh tipoSolicitud = TipoSolicitudRh.desde(request.tipoSolicitud());
        FlujoAprobacion flujo = id == null ? new FlujoAprobacion() : flujos.findById(id).orElseThrow(() -> new NotFoundException("Flujo no encontrado"));
        flujo.setCodigo(request.codigo().trim().toUpperCase(Locale.ROOT)); flujo.setNombre(request.nombre().trim()); flujo.setTipoSolicitud(tipoSolicitud.name());
        flujo.setDescripcion(blankToNull(request.descripcion())); flujo.setActivo(request.activo() == null || request.activo());
        flujo.getPasos().clear();
        if (request.pasos() == null || request.pasos().isEmpty()) throw new InvalidEntryException("El flujo debe tener al menos un aprobador");
        for (FlujoPasoRequest p : request.pasos()) {
            if (p.tipoAprobador() == null || p.referenciaId() == null) throw new InvalidEntryException("Cada paso debe tener un aprobador configurado");
            flujo.getPasos().add(FlujoPaso.builder().flujo(flujo).orden(p.orden() == null ? flujo.getPasos().size() + 1 : p.orden()).nombre(p.nombre() == null || p.nombre().isBlank() ? "Aprobación" : p.nombre()).tipoAprobador(p.tipoAprobador()).referenciaId(p.referenciaId()).modo(p.modo() == null ? ModoAprobacion.UNO : p.modo()).aprobacionesRequeridas(p.aprobacionesRequeridas() == null || p.aprobacionesRequeridas() < 1 ? 1 : p.aprobacionesRequeridas()).build());
        }
        return flujoResponse(flujos.save(flujo));
    }

    @Transactional
    public void eliminarFlujo(Integer id) { FlujoAprobacion flujo = flujos.findById(id).orElseThrow(() -> new NotFoundException("Flujo no encontrado")); flujo.setActivo(false); flujos.save(flujo); }

    @Transactional
    public void reactivarFlujo(Integer id) { FlujoAprobacion flujo = flujos.findById(id).orElseThrow(() -> new NotFoundException("Flujo no encontrado")); flujo.setActivo(true); flujos.save(flujo); }

    @Transactional
    public SolicitudRhResponse crearSolicitud(String username, SolicitudRhRequest request) {
        if (request == null || request.titulo() == null || request.titulo().isBlank()) {
            throw new InvalidEntryException("El tipo y título de la solicitud son obligatorios");
        }
        Persona solicitante = persona(username);
        TipoSolicitudRh tipo = TipoSolicitudRh.desde(request.tipo());
        FlujoAprobacion flujo = flujos.findFirstByTipoSolicitudIgnoreCaseAndActivoTrueOrderByIdFlujoDesc(tipo.name())
                .orElseThrow(() -> new InvalidEntryException("No hay un flujo activo configurado para el tipo " + tipo.getNombre()));
        if (!Boolean.TRUE.equals(flujo.getActivo()) || flujo.getPasos().isEmpty()) throw new InvalidEntryException("El flujo no está disponible");
        Integer minutos = request.minutos();
        BigDecimal montoEstimado = null;
        if (esSolicitudHorasExtra(tipo)) {
            if (minutos == null || minutos <= 0) throw new InvalidEntryException("Indica los minutos de horas extra que deseas solicitar");
            int disponible = saldoHorasExtras(solicitante).minutosDisponibles();
            if (minutos > disponible) throw new InvalidEntryException("No tienes suficientes horas extra disponibles");
            if (tipo == TipoSolicitudRh.REMUNERACION_HORAS_EXTRA && solicitante.getSueldoHora() != null) {
                montoEstimado = solicitante.getSueldoHora().multiply(BigDecimal.valueOf(minutos)).divide(BigDecimal.valueOf(60), 2, java.math.RoundingMode.HALF_UP);
            }
        }
        SolicitudRh solicitud = SolicitudRh.builder().solicitante(solicitante).flujo(flujo).tipo(tipo.name()).titulo(request.titulo().trim()).descripcion(blankToNull(request.descripcion())).fechaInicio(request.fechaInicio()).fechaFin(request.fechaFin()).minutos(minutos).montoEstimado(montoEstimado).datosJson(request.datosJson()).estado(EstadoSolicitudRh.PENDIENTE_APROBACION).actualizadoEn(LocalDateTime.now()).build();
        for (FlujoPaso paso : flujo.getPasos()) {
            List<Persona> aprobadores = resolverAprobadores(paso);
            if (aprobadores.isEmpty()) throw new InvalidEntryException("No hay usuarios configurados para el paso: " + paso.getNombre());
            for (Persona aprobador : aprobadores) solicitud.getAprobaciones().add(SolicitudAprobacion.builder().solicitud(solicitud).aprobador(aprobador).orden(paso.getOrden()).nombrePaso(paso.getNombre()).modo(paso.getModo()).aprobacionesRequeridas(Math.min(paso.getAprobacionesRequeridas(), aprobadores.size())).estado(paso.getOrden().equals(flujo.getPasos().stream().map(FlujoPaso::getOrden).min(Integer::compareTo).orElse(1)) ? EstadoAprobacionRh.PENDIENTE : EstadoAprobacionRh.BLOQUEADA).build());
        }
        solicitud = solicitudes.save(solicitud); auditar("SOLICITUD_RH", solicitud.getIdSolicitud(), AccionAuditoria.CREACION.name(), "Solicitud creada: " + solicitud.getTitulo());
        return solicitudResponse(solicitud);
    }

    public List<SolicitudRhResponse> listarSolicitudes(String username, boolean todas) {
        Persona actual = persona(username);
        return solicitudes.findAllByOrderByCreadoEnDesc().stream()
                .filter(s -> todas
                        || s.getSolicitante().getIdPersona().equals(actual.getIdPersona())
                        || s.getAprobaciones().stream().anyMatch(a -> a.getAprobador().getIdPersona().equals(actual.getIdPersona())))
                .map(this::solicitudResponse).toList();
    }

    @Transactional
    public SolicitudRhResponse responderSolicitud(String username, Integer solicitudId, boolean aprobar, String comentario) {
        Persona actual = persona(username); SolicitudRh solicitud = solicitudes.findById(solicitudId).orElseThrow(() -> new NotFoundException("Solicitud no encontrada"));
        SolicitudAprobacion paso = solicitud.getAprobaciones().stream().filter(a -> a.getAprobador().getIdPersona().equals(actual.getIdPersona()) && a.getEstado() == EstadoAprobacionRh.PENDIENTE).findFirst().orElseThrow(() -> new InvalidEntryException("No tienes una aprobación pendiente para esta solicitud"));
        paso.setComentario(blankToNull(comentario)); paso.setRespondidoEn(LocalDateTime.now()); paso.setEstado(aprobar ? EstadoAprobacionRh.APROBADA : EstadoAprobacionRh.RECHAZADA);
        if (!aprobar) { solicitud.setEstado(EstadoSolicitudRh.RECHAZADA); solicitud.getAprobaciones().stream().filter(a -> a.getEstado() == EstadoAprobacionRh.PENDIENTE || a.getEstado() == EstadoAprobacionRh.BLOQUEADA).forEach(a -> a.setEstado(EstadoAprobacionRh.OMITIDA)); }
        else avanzarSolicitud(solicitud, paso.getOrden());
        if (solicitud.getEstado() == EstadoSolicitudRh.APROBADA && esSolicitudHorasExtra(solicitud)) consumirHorasExtra(solicitud);
        solicitud.setActualizadoEn(LocalDateTime.now()); solicitudes.save(solicitud); auditar("SOLICITUD_RH", solicitudId, AccionAuditoria.ACTUALIZACION.name(), "Solicitud respondida por " + actual.getUsuario());
        return solicitudResponse(solicitud);
    }

    @Transactional
    public SolicitudRhResponse cancelarSolicitud(String username, Integer id) {
        SolicitudRh solicitud = solicitudes.findById(id).orElseThrow(() -> new NotFoundException("Solicitud no encontrada"));
        if (!solicitud.getSolicitante().getUsuario().equalsIgnoreCase(username)) throw new InvalidEntryException("Solo el solicitante puede cancelar esta solicitud");
        if (solicitud.getEstado() != EstadoSolicitudRh.PENDIENTE_APROBACION) throw new InvalidEntryException("La solicitud ya no se puede cancelar");
        solicitud.setEstado(EstadoSolicitudRh.CANCELADA); solicitud.getAprobaciones().stream().filter(a -> a.getEstado() == EstadoAprobacionRh.PENDIENTE || a.getEstado() == EstadoAprobacionRh.BLOQUEADA).forEach(a -> a.setEstado(EstadoAprobacionRh.OMITIDA));
        return solicitudResponse(solicitudes.save(solicitud));
    }

    public List<HoraExtraResponse> listarHorasExtras(String username, boolean todas) {
        Persona actual = persona(username);
        return (todas ? horasExtras.findAllByOrderByFechaDescCreadoEnDesc() : horasExtras.findByPersonaIdPersonaOrderByFechaDesc(actual.getIdPersona())).stream().map(this::horaExtraResponse).toList();
    }

    public HoraExtraSaldoResponse saldoHorasExtras(String username) {
        return saldoHorasExtras(persona(username));
    }

    @Transactional
    public HoraExtraResponse crearHoraExtra(String username, HoraExtraRequest request) {
        Persona actual = persona(username);
        if (!tieneAutoridad("RH_HORAS_EXTRAS_ADMIN")) throw new InvalidEntryException("Las horas extra se generan automáticamente al registrar la salida");
        Persona persona = request.personaId() == null ? actual : persona(request.personaId());
        if (!persona.getIdPersona().equals(actual.getIdPersona()) && !tieneAutoridad("RH_HORAS_EXTRAS_ADMIN")) {
            throw new InvalidEntryException("Solo Recursos Humanos puede registrar horas para otro empleado");
        }
        validarHoraExtra(request);
        HoraExtra hora = HoraExtra.builder().persona(persona).fecha(request.fecha()).minutos(request.minutos()).motivo(blankToNull(request.motivo())).compensacion(request.compensacion()).monto(request.monto()).fechaCompensacion(request.fechaCompensacion()).estado(EstadoHoraExtra.PENDIENTE).build();
        return horaExtraResponse(horasExtras.save(hora));
    }

    @Transactional
    public HoraExtraResponse actualizarHoraExtra(String username, Integer id, HoraExtraRequest request) {
        Persona actual = persona(username);
        HoraExtra hora = horasExtras.findById(id).orElseThrow(() -> new NotFoundException("Hora extra no encontrada"));
        if (hora.getEstado() != EstadoHoraExtra.PENDIENTE) throw new InvalidEntryException("Solo se pueden editar horas pendientes");
        if (hora.getAsistencia() == null && !tieneAutoridad("RH_HORAS_EXTRAS_ADMIN")) throw new InvalidEntryException("Las horas extra se generan automáticamente al registrar la salida");
        if (!hora.getPersona().getIdPersona().equals(actual.getIdPersona()) && !tieneAutoridad("RH_HORAS_EXTRAS_ADMIN")) {
            throw new InvalidEntryException("No puedes editar horas de otro empleado");
        }
        validarHoraExtra(request);
        Persona persona = request.personaId() == null ? actual : persona(request.personaId());
        if (!persona.getIdPersona().equals(actual.getIdPersona()) && !tieneAutoridad("RH_HORAS_EXTRAS_ADMIN")) {
            throw new InvalidEntryException("Solo Recursos Humanos puede registrar horas para otro empleado");
        }
        hora.setPersona(persona); hora.setFecha(request.fecha()); hora.setMinutos(request.minutos()); hora.setMotivo(blankToNull(request.motivo())); hora.setCompensacion(request.compensacion()); hora.setMonto(request.monto()); hora.setFechaCompensacion(request.fechaCompensacion());
        return horaExtraResponse(horasExtras.save(hora));
    }

    @Transactional
    public void eliminarHoraExtra(String username, Integer id) {
        Persona actual = persona(username);
        HoraExtra hora = horasExtras.findById(id).orElseThrow(() -> new NotFoundException("Hora extra no encontrada"));
        if (hora.getEstado() != EstadoHoraExtra.PENDIENTE) throw new InvalidEntryException("Solo se pueden eliminar horas pendientes");
        if (hora.getAsistencia() == null && !tieneAutoridad("RH_HORAS_EXTRAS_ADMIN")) throw new InvalidEntryException("Las horas extra se generan automáticamente al registrar la salida");
        if (!hora.getPersona().getIdPersona().equals(actual.getIdPersona()) && !tieneAutoridad("RH_HORAS_EXTRAS_ADMIN")) throw new InvalidEntryException("No puedes eliminar horas de otro empleado");
        horasExtras.delete(hora);
    }

    @Transactional
    public HoraExtraResponse responderHoraExtra(String username, Integer id, boolean aprobar) {
        HoraExtra hora = horasExtras.findById(id).orElseThrow(() -> new NotFoundException("Hora extra no encontrada"));
        if (hora.getEstado() != EstadoHoraExtra.PENDIENTE) throw new InvalidEntryException("Solo se pueden responder horas pendientes");
        Persona aprobador = persona(username); hora.setAprobador(aprobador); hora.setEstado(aprobar ? EstadoHoraExtra.APROBADA : EstadoHoraExtra.RECHAZADA);
        return horaExtraResponse(horasExtras.save(hora));
    }

    private void avanzarSolicitud(SolicitudRh solicitud, Integer orden) {
        List<SolicitudAprobacion> actuales = solicitud.getAprobaciones().stream().filter(a -> a.getOrden().equals(orden)).toList();
        SolicitudAprobacion ejemplo = actuales.get(0);
        long aprobadas = actuales.stream().filter(a -> a.getEstado() == EstadoAprobacionRh.APROBADA).count();
        boolean terminado = ejemplo.getModo() == ModoAprobacion.UNO ? aprobadas >= 1 : aprobadas >= ejemplo.getAprobacionesRequeridas();
        if (!terminado) return;
        actuales.stream().filter(a -> a.getEstado() == EstadoAprobacionRh.PENDIENTE).forEach(a -> a.setEstado(EstadoAprobacionRh.OMITIDA));
        Optional<Integer> siguiente = solicitud.getAprobaciones().stream().filter(a -> a.getOrden() > orden).map(SolicitudAprobacion::getOrden).min(Integer::compareTo);
        if (siguiente.isEmpty()) { solicitud.setEstado(EstadoSolicitudRh.APROBADA); return; }
        solicitud.getAprobaciones().stream().filter(a -> a.getOrden().equals(siguiente.get()) && a.getEstado() == EstadoAprobacionRh.BLOQUEADA).forEach(a -> a.setEstado(EstadoAprobacionRh.PENDIENTE));
    }

    private List<Persona> resolverAprobadores(FlujoPaso paso) {
        return switch (paso.getTipoAprobador()) {
            case PERSONA -> List.of(persona(paso.getReferenciaId()));
            case ROL -> personas.findByRolIdRolAndActivaTrue(paso.getReferenciaId());
            case RESPONSABLE_AREA -> areas.findById(paso.getReferenciaId()).map(AreaOrganizacional::getResponsable).filter(Objects::nonNull).map(List::of).orElse(List.of());
        };
    }

    private Persona persona(Integer id) { return personas.findById(id).orElseThrow(() -> new NotFoundException("Empleado no encontrado")); }
    private Persona persona(String username) { return personas.findByUsuarioIgnoreCase(username).orElseThrow(() -> new NotFoundException("Usuario no encontrado")); }
    private void validarHoraExtra(HoraExtraRequest request) {
        if (request == null || request.fecha() == null || request.minutos() == null || request.minutos() <= 0 || request.compensacion() == null) throw new InvalidEntryException("Fecha, minutos y compensación son obligatorios");
        if (request.compensacion() == TipoCompensacionHoraExtra.DINERO && (request.monto() == null || request.monto().signum() < 0)) throw new InvalidEntryException("Indica un monto válido para la compensación monetaria");
        if (request.compensacion() == TipoCompensacionHoraExtra.TIEMPO && request.fechaCompensacion() == null) throw new InvalidEntryException("Indica la fecha del tiempo compensatorio");
    }
    private boolean esSolicitudHorasExtra(TipoSolicitudRh tipo) { return tipo == TipoSolicitudRh.REMUNERACION_HORAS_EXTRA || tipo == TipoSolicitudRh.COMPENSACION_HORAS_EXTRA; }
    private boolean esSolicitudHorasExtra(SolicitudRh solicitud) { return TipoSolicitudRh.REMUNERACION_HORAS_EXTRA.name().equals(solicitud.getTipo()) || TipoSolicitudRh.COMPENSACION_HORAS_EXTRA.name().equals(solicitud.getTipo()); }
    private HoraExtraSaldoResponse saldoHorasExtras(Persona persona) {
        List<HoraExtra> registros = horasExtras.findByPersonaIdPersonaOrderByFechaDesc(persona.getIdPersona());
        int acumulados = registros.stream().filter(h -> h.getEstado() == EstadoHoraExtra.ACUMULADA).mapToInt(h -> h.getMinutos() == null ? 0 : h.getMinutos()).sum();
        int utilizados = registros.stream().filter(h -> h.getEstado() == EstadoHoraExtra.ACUMULADA).mapToInt(h -> h.getMinutosUtilizados() == null ? 0 : h.getMinutosUtilizados()).sum();
        int solicitados = solicitudes.findAll().stream().filter(s -> s.getSolicitante().getIdPersona().equals(persona.getIdPersona()) && esSolicitudHorasExtra(s) && s.getEstado() == EstadoSolicitudRh.PENDIENTE_APROBACION).mapToInt(s -> s.getMinutos() == null ? 0 : s.getMinutos()).sum();
        int disponibles = Math.max(0, acumulados - utilizados - solicitados);
        BigDecimal monto = persona.getSueldoHora() == null ? BigDecimal.ZERO : persona.getSueldoHora().multiply(BigDecimal.valueOf(disponibles)).divide(BigDecimal.valueOf(60), 2, java.math.RoundingMode.HALF_UP);
        return new HoraExtraSaldoResponse(acumulados, solicitados, disponibles, monto);
    }
    private void consumirHorasExtra(SolicitudRh solicitud) {
        int restantes = solicitud.getMinutos() == null ? 0 : solicitud.getMinutos();
        List<HoraExtra> registros = horasExtras.findByPersonaIdPersonaOrderByFechaDesc(solicitud.getSolicitante().getIdPersona()).stream().filter(h -> h.getEstado() == EstadoHoraExtra.ACUMULADA).sorted(Comparator.comparing(HoraExtra::getFecha)).toList();
        for (HoraExtra hora : registros) {
            int disponibles = Math.max(0, (hora.getMinutos() == null ? 0 : hora.getMinutos()) - (hora.getMinutosUtilizados() == null ? 0 : hora.getMinutosUtilizados()));
            if (disponibles == 0) continue;
            int usados = Math.min(disponibles, restantes);
            hora.setMinutosUtilizados((hora.getMinutosUtilizados() == null ? 0 : hora.getMinutosUtilizados()) + usados);
            horasExtras.save(hora);
            restantes -= usados;
            if (restantes == 0) break;
        }
        if (restantes > 0) throw new InvalidEntryException("El saldo de horas extra cambió y ya no es suficiente");
    }
    private String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private String nombre(Persona p) { return p.getNombre() + " " + p.getApellido(); }
    private void auditar(String entidad, Integer id, String accion, String detalle) { auditoria.registrar(entidad, id, accion, usuarioActual(), detalle); }
    private String usuarioActual() { var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication(); return auth == null ? "SISTEMA" : auth.getName(); }
    private boolean tieneAutoridad(String autoridad) {
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> autoridad.equals(a.getAuthority()));
    }

    private AreaOrganizacionalResponse areaResponse(AreaOrganizacional a) { return new AreaOrganizacionalResponse(a.getIdArea(), a.getNombre(), a.getCodigo(), a.getDescripcion(), a.getAreaPadre() == null ? null : a.getAreaPadre().getIdArea(), a.getAreaPadre() == null ? null : a.getAreaPadre().getNombre(), a.getResponsable() == null ? null : a.getResponsable().getIdPersona(), a.getResponsable() == null ? null : nombre(a.getResponsable()), a.getActivo()); }
    private PuestoResponse puestoResponse(Puesto p) { return new PuestoResponse(p.getIdPuesto(), p.getNombre(), p.getDescripcion(), p.getArea() == null ? null : p.getArea().getIdArea(), p.getArea() == null ? null : p.getArea().getNombre(), p.getActivo()); }
    private OrganizacionPersonaResponse organizacionResponse(PersonaOrganizacion o) { return new OrganizacionPersonaResponse(o.getIdPersonaOrganizacion(), o.getPersona().getIdPersona(), nombre(o.getPersona()), o.getPersona().getUsuario(), o.getArea() == null ? null : o.getArea().getIdArea(), o.getArea() == null ? null : o.getArea().getNombre(), o.getPuesto() == null ? null : o.getPuesto().getIdPuesto(), o.getPuesto() == null ? null : o.getPuesto().getNombre(), o.getFechaIngreso(), o.getActivo()); }
    private FlujoAprobacionResponse flujoResponse(FlujoAprobacion f) { return new FlujoAprobacionResponse(f.getIdFlujo(), f.getCodigo(), f.getNombre(), f.getTipoSolicitud(), f.getDescripcion(), f.getActivo(), f.getPasos().stream().sorted(Comparator.comparing(FlujoPaso::getOrden)).map(p -> new FlujoPasoResponse(p.getIdPaso(), p.getOrden(), p.getNombre(), p.getTipoAprobador(), p.getReferenciaId(), p.getModo(), p.getAprobacionesRequeridas())).toList()); }
    private SolicitudRhResponse solicitudResponse(SolicitudRh s) { return new SolicitudRhResponse(s.getIdSolicitud(), s.getSolicitante().getIdPersona(), nombre(s.getSolicitante()), s.getTipo(), s.getTitulo(), s.getDescripcion(), s.getFechaInicio(), s.getFechaFin(), s.getMinutos(), s.getMontoEstimado(), s.getEstado(), s.getFlujo() == null ? null : s.getFlujo().getNombre(), s.getCreadoEn(), s.getAprobaciones().stream().map(a -> new SolicitudAprobacionResponse(a.getIdAprobacion(), a.getOrden(), a.getNombrePaso(), nombre(a.getAprobador()), a.getAprobador().getUsuario(), a.getEstado(), a.getComentario(), a.getRespondidoEn())).toList()); }
    private HoraExtraResponse horaExtraResponse(HoraExtra h) { return new HoraExtraResponse(h.getIdHoraExtra(), h.getPersona().getIdPersona(), nombre(h.getPersona()), h.getFecha(), h.getMinutos(), h.getMinutosUtilizados(), h.getMotivo(), h.getCompensacion(), h.getMonto(), h.getEstado(), h.getAprobador() == null ? null : nombre(h.getAprobador()), h.getFechaCompensacion(), h.getCreadoEn(), h.getAsistencia() != null); }
}
