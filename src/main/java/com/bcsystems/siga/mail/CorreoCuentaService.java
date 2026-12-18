package com.bcsystems.siga.mail;

import com.bcsystems.siga.domain.CorreoCuenta;
import com.bcsystems.siga.domain.Persona;
import com.bcsystems.siga.domain.en.AccionAuditoria;
import com.bcsystems.siga.dto.CorreoCuentaResponse;
import com.bcsystems.siga.exception.InvalidEntryException;
import com.bcsystems.siga.repository.CorreoCuentaRepository;
import com.bcsystems.siga.repository.PersonaRepository;
import com.bcsystems.siga.service.AuditoriaService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class CorreoCuentaService {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private final CorreoCuentaRepository cuentaRepository;
    private final PersonaRepository personaRepository;
    private final MailCredentialCipher cipher;
    private final IonosMailClient mailClient;
    private final AuditoriaService auditoriaService;
    private final String domain;

    public CorreoCuentaService(CorreoCuentaRepository cuentaRepository,
                               PersonaRepository personaRepository,
                               MailCredentialCipher cipher,
                               IonosMailClient mailClient,
                               AuditoriaService auditoriaService,
                               @Value("${app.mail.domain:}") String domain) {
        this.cuentaRepository = cuentaRepository;
        this.personaRepository = personaRepository;
        this.cipher = cipher;
        this.mailClient = mailClient;
        this.auditoriaService = auditoriaService;
        this.domain = domain == null ? "" : domain.trim().toLowerCase(Locale.ROOT).replaceFirst("^@", "");
    }

    @Transactional
    public CorreoCuenta provisionar(Persona persona, String correo, String password, String usuarioAuditoria) {
        String normalized = validarCorreo(correo);
        if (password == null || password.isBlank()) throw new InvalidEntryException("La contraseña IONOS es obligatoria");
        cuentaRepository.findByCorreoIgnoreCase(normalized).ifPresent(existing -> {
            if (existing.getPersona() != null && !existing.getPersona().getIdPersona().equals(persona.getIdPersona())) throw new InvalidEntryException("La cuenta de correo ya está vinculada a otro usuario");
        });
        validarIonos(normalized, password);
        CorreoCuenta cuenta = cuentaRepository.findByPersonaIdPersona(persona.getIdPersona()).orElseGet(CorreoCuenta::new);
        cuenta.setPersona(persona);
        cuenta.setCorreo(normalized);
        cuenta.setPasswordCifrada(cipher.encrypt(password));
        cuenta.setActiva(true);
        cuenta.setUltimaConexion(java.time.LocalDateTime.now());
        cuenta.setUltimoError(null);
        cuenta = cuentaRepository.save(cuenta);
        auditoriaService.registrar("CORREO_CUENTA", cuenta.getIdCorreoCuenta().intValue(), AccionAuditoria.ACTUALIZACION.name(), usuarioAuditoria, "Cuenta IONOS validada y vinculada");
        return cuenta;
    }

    public void validarIonos(String correo, String password) {
        try {
            mailClient.validarCredenciales(correo, password);
        } catch (RuntimeException ex) {
            throw new InvalidEntryException("Las credenciales IONOS no son válidas o el servicio no está disponible");
        }
    }

    @Transactional
    public boolean validarLogin(Persona persona, String password) {
        CorreoCuenta cuenta = cuentaRepository.findByPersonaIdPersona(persona.getIdPersona()).orElse(null);
        if (cuenta == null) return false;
        if (!Boolean.TRUE.equals(cuenta.getActiva())) throw new InvalidEntryException("La cuenta de correo está inactiva");
        try {
            mailClient.validarCredenciales(cuenta.getCorreo(), password);
            cuenta.setPasswordCifrada(cipher.encrypt(password));
            cuenta.setUltimaConexion(java.time.LocalDateTime.now());
            cuenta.setUltimoError(null);
            cuentaRepository.save(cuenta);
            return true;
        } catch (RuntimeException ex) {
            cuenta.setUltimoError("No se pudo validar la conexión");
            cuentaRepository.save(cuenta);
            throw new InvalidEntryException("Credenciales IONOS inválidas");
        }
    }

    public CorreoCuenta cuentaDe(String usuario) {
        Persona persona = personaRepository.findByUsuarioIgnoreCase(usuario).orElseThrow(() -> new InvalidEntryException("Usuario no encontrado"));
        return cuentaRepository.findByPersonaIdPersona(persona.getIdPersona()).orElseThrow(() -> new InvalidEntryException("El usuario no tiene una cuenta IONOS configurada"));
    }

    public boolean tieneCuenta(Integer personaId) { return cuentaRepository.findByPersonaIdPersona(personaId).isPresent(); }

    public CorreoCuentaResponse respuesta(String usuario) {
        CorreoCuenta c = cuentaDe(usuario);
        return new CorreoCuentaResponse(c.getCorreo(), Boolean.TRUE.equals(c.getActiva()), c.getUltimaConexion(), c.getUltimoError());
    }

    public String passwordDe(CorreoCuenta cuenta) { return cipher.decrypt(cuenta.getPasswordCifrada()); }

    public String normalizarCorreo(String correo) { return validarCorreo(correo); }

    private String validarCorreo(String correo) {
        String normalized = correo == null ? "" : correo.trim().toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(normalized).matches()) throw new InvalidEntryException("Debes indicar un correo IONOS válido");
        if (!domain.isBlank() && !normalized.endsWith("@" + domain)) throw new InvalidEntryException("El correo debe pertenecer al dominio IONOS configurado");
        return normalized;
    }
}
