package com.bcsystems.siga.service;

import com.bcsystems.siga.domain.*;
import com.bcsystems.siga.domain.en.*;
import com.bcsystems.siga.dto.*;
import com.bcsystems.siga.exception.InvalidEntryException;
import com.bcsystems.siga.exception.NotFoundException;
import com.bcsystems.siga.mail.CorreoCuentaService;
import com.bcsystems.siga.mail.IonosMailClient;
import com.bcsystems.siga.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class CompendioService {
    private static final SecureRandom OTP_RANDOM = new SecureRandom();
    private final CompendioDocumentoRepository documentos;
    private final DocumentoFirmaRepository firmas;
    private final PersonaRepository personas;
    private final CorreoCuentaService cuentas;
    private final IonosMailClient mail;
    private final AuditoriaService auditoria;
    private final Path root;

    public CompendioService(CompendioDocumentoRepository documentos, DocumentoFirmaRepository firmas, PersonaRepository personas,
                            CorreoCuentaService cuentas, IonosMailClient mail, AuditoriaService auditoria,
                            @Value("${app.upload.private-dir:./uploads/privados}") String uploadDir) {
        this.documentos = documentos; this.firmas = firmas; this.personas = personas; this.cuentas = cuentas; this.mail = mail; this.auditoria = auditoria;
        this.root = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public List<CompendioDocumentoResponse> listar(String username) {
        return listar(username, false);
    }

    public List<CompendioDocumentoResponse> listar(String username, boolean todas) {
        Persona persona = persona(username);
        List<CompendioDocumento> disponibles = todas ? documentos.findByVigenteTrueOrderByCategoriaAscTituloAsc() : documentos.findByVigenteTrueAndPublicadoTrueOrderByCategoriaAscTituloAsc();
        return disponibles.stream().map(d -> respuesta(d, firmas.findByDocumentoIdDocumentoAndPersonaIdPersona(d.getIdDocumento(), persona.getIdPersona()).orElse(null))).toList();
    }

    @Transactional
    public CompendioDocumentoResponse subir(String username, String titulo, String categoria, String descripcion, boolean requiereLectura, boolean requiereFirma, MultipartFile archivo) {
        if (titulo == null || titulo.isBlank() || categoria == null || categoria.isBlank()) throw new InvalidEntryException("Título y categoría son obligatorios");
        if (archivo == null || archivo.isEmpty()) throw new InvalidEntryException("Selecciona un archivo");
        try {
            Persona persona = persona(username); Path dir = root.resolve("compendio").normalize(); if (!dir.startsWith(root)) throw new InvalidEntryException("Ruta inválida"); Files.createDirectories(dir);
            String original = Paths.get(Objects.requireNonNullElse(archivo.getOriginalFilename(), "documento")).getFileName().toString(); String stored = UUID.randomUUID() + extension(original); Path target = dir.resolve(stored).normalize(); Files.copy(archivo.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            CompendioDocumento doc = CompendioDocumento.builder().titulo(titulo.trim()).categoria(categoria.trim()).descripcion(blank(descripcion)).nombreArchivo(original).nombreGuardado(stored).rutaPrivada(root.relativize(target).toString().replace('\\', '/')).tipoContenido(Objects.requireNonNullElse(archivo.getContentType(), "application/octet-stream")).tamano(archivo.getSize()).version(1).vigente(true).publicado(true).requiereLectura(requiereLectura).requiereFirma(requiereFirma).subidoPor(username).hashArchivo(hash(target)).build();
            doc = documentos.save(doc); auditoria.registrar("COMPENDIO_DOCUMENTO", doc.getIdDocumento(), AccionAuditoria.CREACION.name(), username, "Documento publicado: " + doc.getTitulo()); return respuesta(doc, null);
        } catch (IOException ex) { throw new IllegalStateException("No se pudo guardar el documento", ex); }
    }

    public Archivo descargar(Integer id) { CompendioDocumento doc = documentos.findById(id).orElseThrow(() -> new NotFoundException("Documento no encontrado")); if (!Boolean.TRUE.equals(doc.getVigente()) || !Boolean.TRUE.equals(doc.getPublicado())) throw new NotFoundException("Documento no disponible"); Path path = root.resolve(doc.getRutaPrivada()).normalize(); if (!path.startsWith(root) || !Files.isReadable(path)) throw new NotFoundException("Archivo no encontrado"); return new Archivo(new FileSystemResource(path), doc.getNombreArchivo(), doc.getTipoContenido()); }

    @Transactional
    public CompendioDocumentoResponse actualizar(String username, Integer id, CompendioActualizarRequest request) {
        if (request == null) throw new InvalidEntryException("Los datos del documento son obligatorios");
        CompendioDocumento doc = documentos.findById(id).orElseThrow(() -> new NotFoundException("Documento no encontrado"));
        if (request.titulo() != null && !request.titulo().isBlank()) doc.setTitulo(request.titulo().trim());
        if (request.categoria() != null && !request.categoria().isBlank()) doc.setCategoria(request.categoria().trim());
        doc.setDescripcion(blank(request.descripcion()));
        if (request.publicado() != null) doc.setPublicado(request.publicado());
        if (request.requiereLectura() != null) doc.setRequiereLectura(request.requiereLectura());
        if (request.requiereFirma() != null) doc.setRequiereFirma(request.requiereFirma());
        doc = documentos.save(doc);
        return respuesta(doc, firmas.findByDocumentoIdDocumentoAndPersonaIdPersona(id, persona(username).getIdPersona()).orElse(null));
    }

    @Transactional
    public void eliminar(Integer id) {
        CompendioDocumento doc = documentos.findById(id).orElseThrow(() -> new NotFoundException("Documento no encontrado"));
        doc.setVigente(false);
        doc.setPublicado(false);
        documentos.save(doc);
    }

    @Transactional
    public FirmaDocumentoResponse solicitarFirma(String username, Integer documentoId, String ip, String userAgent) {
        Persona persona = persona(username); CompendioDocumento doc = documentos.findById(documentoId).orElseThrow(() -> new NotFoundException("Documento no encontrado"));
        if (!Boolean.TRUE.equals(doc.getRequiereFirma())) throw new InvalidEntryException("Este documento no requiere firma");
        DocumentoFirma firma = firmas.findByDocumentoIdDocumentoAndPersonaIdPersona(documentoId, persona.getIdPersona()).orElseGet(DocumentoFirma::new);
        String otp = String.format("%06d", OTP_RANDOM.nextInt(1_000_000)); firma.setDocumento(doc); firma.setPersona(persona); firma.setEstado(EstadoFirmaDocumento.OTP_ENVIADO); firma.setOtpHash(hashText(otp)); firma.setOtpExpira(LocalDateTime.now().plusMinutes(10)); firma.setIntentos(0); firma.setSolicitadoEn(LocalDateTime.now()); firma.setFirmadoEn(null); firma.setHashDocumento(doc.getHashArchivo()); firma.setIp(ip); firma.setUserAgent(userAgent); firma = firmas.save(firma);
        var cuenta = cuentas.cuentaDe(username); mail.enviar(cuenta.getCorreo(), cuentas.passwordDe(cuenta), new IonosMailClient.CorreoEnvio(cuenta.getCorreo(), "", "", "Código para firmar: " + doc.getTitulo(), "Tu código OTP es " + otp + ". Es válido durante 10 minutos.", List.of()));
        return firmaResponse(firma);
    }

    @Transactional
    public FirmaDocumentoResponse confirmarFirma(String username, Integer documentoId, String otp) {
        Persona persona = persona(username); DocumentoFirma firma = firmas.findByDocumentoIdDocumentoAndPersonaIdPersona(documentoId, persona.getIdPersona()).orElseThrow(() -> new InvalidEntryException("No existe una firma pendiente"));
        if (firma.getEstado() != EstadoFirmaDocumento.OTP_ENVIADO || firma.getOtpExpira() == null || firma.getOtpExpira().isBefore(LocalDateTime.now())) { firma.setEstado(EstadoFirmaDocumento.EXPIRADO); firmas.save(firma); throw new InvalidEntryException("El código OTP expiró"); }
        if (otp == null || !hashText(otp.trim()).equals(firma.getOtpHash())) { firma.setIntentos(firma.getIntentos() + 1); if (firma.getIntentos() >= 5) firma.setEstado(EstadoFirmaDocumento.RECHAZADO); firmas.save(firma); throw new InvalidEntryException("Código OTP incorrecto"); }
        firma.setEstado(EstadoFirmaDocumento.FIRMADO); firma.setFirmadoEn(LocalDateTime.now()); firma.setOtpHash(null); firmas.save(firma); auditoria.registrar("DOCUMENTO_FIRMA", firma.getIdFirma(), AccionAuditoria.CREACION.name(), username, "Documento firmado: " + firma.getDocumento().getTitulo()); return firmaResponse(firma);
    }

    private Persona persona(String username) { return personas.findByUsuarioIgnoreCase(username).orElseThrow(() -> new NotFoundException("Usuario no encontrado")); }
    private String blank(String s) { return s == null || s.isBlank() ? null : s.trim(); }
    private String extension(String name) { int i = name.lastIndexOf('.'); return i >= 0 ? name.substring(i).replaceAll("[^a-zA-Z0-9.]", "") : ""; }
    private String hash(Path path) throws IOException { try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))); } catch (Exception e) { throw new IOException("No se pudo calcular hash", e); } }
    private String hashText(String value) { try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8))); } catch (Exception e) { throw new IllegalStateException(e); } }
    private CompendioDocumentoResponse respuesta(CompendioDocumento d, DocumentoFirma f) { return new CompendioDocumentoResponse(d.getIdDocumento(), d.getTitulo(), d.getCategoria(), d.getDescripcion(), d.getNombreArchivo(), d.getTipoContenido(), d.getTamano(), d.getVersion(), d.getRequiereLectura(), d.getRequiereFirma(), d.getSubidoPor(), d.getFechaPublicacion(), "/api/v1/rh/compendio/" + d.getIdDocumento() + "/descarga", f == null ? null : f.getEstado().name()); }
    private FirmaDocumentoResponse firmaResponse(DocumentoFirma f) { return new FirmaDocumentoResponse(f.getIdFirma(), f.getDocumento().getIdDocumento(), f.getEstado(), f.getSolicitadoEn(), f.getFirmadoEn()); }
    public record Archivo(Resource recurso, String nombre, String tipoContenido) {}
}
