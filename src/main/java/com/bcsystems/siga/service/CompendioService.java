package com.bcsystems.siga.service;

import com.bcsystems.siga.domain.*;
import com.bcsystems.siga.domain.en.*;
import com.bcsystems.siga.dto.*;
import com.bcsystems.siga.exception.InvalidEntryException;
import com.bcsystems.siga.exception.NotFoundException;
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
import java.time.LocalDateTime;
import java.util.*;

@Service
public class CompendioService {
    private final CompendioDocumentoRepository documentos;
    private final DocumentoFirmaRepository firmas;
    private final PersonaRepository personas;
    private final AuditoriaService auditoria;
    private final Path root;

    public CompendioService(CompendioDocumentoRepository documentos, DocumentoFirmaRepository firmas, PersonaRepository personas,
                            AuditoriaService auditoria,
                            @Value("${app.upload.private-dir:./uploads/privados}") String uploadDir) {
        this.documentos = documentos; this.firmas = firmas; this.personas = personas; this.auditoria = auditoria;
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
    public CompendioDocumentoResponse subir(String username, String titulo, String categoria, String descripcion, boolean requiereLectura, boolean requiereFirma, String tipoRelacionado, MultipartFile archivo) {
        if (titulo == null || titulo.isBlank() || categoria == null || categoria.isBlank()) throw new InvalidEntryException("Título y categoría son obligatorios");
        if (archivo == null || archivo.isEmpty()) throw new InvalidEntryException("Selecciona un archivo");
        if (requiereFirma && !esPdf(archivo)) throw new InvalidEntryException("Los documentos que requieren firma deben estar en formato PDF");
        try {
            Persona persona = persona(username); Path dir = root.resolve("compendio").normalize(); if (!dir.startsWith(root)) throw new InvalidEntryException("Ruta inválida"); Files.createDirectories(dir);
            String original = Paths.get(Objects.requireNonNullElse(archivo.getOriginalFilename(), "documento")).getFileName().toString(); String stored = UUID.randomUUID() + extension(original); Path target = dir.resolve(stored).normalize(); Files.copy(archivo.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            TipoDocumentoPersona relacionado = parseTipoRelacionado(tipoRelacionado);
            CompendioDocumento doc = CompendioDocumento.builder().titulo(titulo.trim()).categoria(categoria.trim()).descripcion(blank(descripcion)).nombreArchivo(original).nombreGuardado(stored).rutaPrivada(root.relativize(target).toString().replace('\\', '/')).tipoContenido(Objects.requireNonNullElse(archivo.getContentType(), "application/octet-stream")).tamano(archivo.getSize()).version(1).grupoVersion(UUID.randomUUID().toString()).tipoDocumentoRelacionado(relacionado).vigente(true).publicado(true).requiereLectura(requiereLectura).requiereFirma(requiereFirma).subidoPor(username).hashArchivo(hash(target)).build();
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
        if (Boolean.TRUE.equals(request.requiereFirma()) && !"application/pdf".equalsIgnoreCase(doc.getTipoContenido())) {
            throw new InvalidEntryException("Los documentos que requieren firma deben estar en formato PDF");
        }
        if (request.requiereFirma() != null) doc.setRequiereFirma(request.requiereFirma());
        if (request.tipoDocumentoRelacionado() != null) doc.setTipoDocumentoRelacionado(parseTipoRelacionado(request.tipoDocumentoRelacionado()));
        doc = documentos.save(doc);
        return respuesta(doc, firmas.findByDocumentoIdDocumentoAndPersonaIdPersona(id, persona(username).getIdPersona()).orElse(null));
    }

    @Transactional
    public CompendioDocumentoResponse reemplazar(String username, Integer id, String titulo, String categoria, String descripcion,
                                                  boolean requiereLectura, boolean requiereFirma, String tipoRelacionado, MultipartFile archivo) {
        CompendioDocumento anterior = documentos.findById(id).orElseThrow(() -> new NotFoundException("Documento no encontrado"));
        if (archivo == null || archivo.isEmpty()) throw new InvalidEntryException("Selecciona el nuevo archivo");
        if (requiereFirma && !esPdf(archivo)) throw new InvalidEntryException("Los documentos que requieren firma deben estar en formato PDF");
        try {
            Path dir = root.resolve("compendio").normalize();
            Files.createDirectories(dir);
            String original = Paths.get(Objects.requireNonNullElse(archivo.getOriginalFilename(), "documento")).getFileName().toString();
            String stored = UUID.randomUUID() + extension(original);
            Path target = dir.resolve(stored).normalize();
            Files.copy(archivo.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            String grupo = anterior.getGrupoVersion() == null ? UUID.randomUUID().toString() : anterior.getGrupoVersion();
            int version = documentos.findByGrupoVersionOrderByVersionAsc(grupo).stream()
                    .mapToInt(d -> d.getVersion() == null ? 0 : d.getVersion()).max()
                    .orElse(anterior.getVersion() == null ? 0 : anterior.getVersion()) + 1;
            anterior.setVigente(false);
            anterior.setPublicado(false);
            anterior.setGrupoVersion(grupo);
            documentos.save(anterior);
            CompendioDocumento nuevo = CompendioDocumento.builder()
                    .titulo(blank(titulo) == null ? anterior.getTitulo() : titulo.trim())
                    .categoria(blank(categoria) == null ? anterior.getCategoria() : categoria.trim())
                    .descripcion(blank(descripcion))
                    .nombreArchivo(original).nombreGuardado(stored)
                    .rutaPrivada(root.relativize(target).toString().replace('\\', '/'))
                    .tipoContenido(Objects.requireNonNullElse(archivo.getContentType(), "application/octet-stream"))
                    .tamano(archivo.getSize()).version(version).grupoVersion(grupo)
                    .tipoDocumentoRelacionado(tipoRelacionado == null ? anterior.getTipoDocumentoRelacionado() : parseTipoRelacionado(tipoRelacionado))
                    .vigente(true).publicado(true).requiereLectura(requiereLectura).requiereFirma(requiereFirma)
                    .subidoPor(username).hashArchivo(hash(target)).build();
            nuevo = documentos.save(nuevo);
            auditoria.registrar("COMPENDIO_DOCUMENTO", nuevo.getIdDocumento(), AccionAuditoria.ACTUALIZACION.name(), username, "Nueva versión publicada: v" + version);
            return respuesta(nuevo, null);
        } catch (IOException ex) { throw new IllegalStateException("No se pudo reemplazar el documento", ex); }
    }

    public List<CompendioDocumentoResponse> historial(Integer id) {
        CompendioDocumento doc = documentos.findById(id).orElseThrow(() -> new NotFoundException("Documento no encontrado"));
        String grupo = doc.getGrupoVersion();
        List<CompendioDocumento> versiones = grupo == null ? List.of(doc) : documentos.findByGrupoVersionOrderByVersionAsc(grupo);
        return versiones.stream().map(item -> respuesta(item, null)).toList();
    }

    @Transactional
    public void eliminar(Integer id) {
        CompendioDocumento doc = documentos.findById(id).orElseThrow(() -> new NotFoundException("Documento no encontrado"));
        doc.setVigente(false);
        doc.setPublicado(false);
        documentos.save(doc);
    }

    private Persona persona(String username) { return personas.findByUsuarioIgnoreCase(username).orElseThrow(() -> new NotFoundException("Usuario no encontrado")); }
    private String blank(String s) { return s == null || s.isBlank() ? null : s.trim(); }
    private String extension(String name) { int i = name.lastIndexOf('.'); return i >= 0 ? name.substring(i).replaceAll("[^a-zA-Z0-9.]", "") : ""; }
    private String hash(Path path) throws IOException { try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))); } catch (Exception e) { throw new IOException("No se pudo calcular hash", e); } }
    private CompendioDocumentoResponse respuesta(CompendioDocumento d, DocumentoFirma f) { return new CompendioDocumentoResponse(d.getIdDocumento(), d.getTitulo(), d.getCategoria(), d.getDescripcion(), d.getNombreArchivo(), d.getTipoContenido(), d.getTamano(), d.getVersion(), d.getVigente(), d.getRequiereLectura(), d.getRequiereFirma(), d.getSubidoPor(), d.getFechaPublicacion(), "/api/v1/rh/compendio/" + d.getIdDocumento() + "/descarga", f == null ? null : f.getEstado().name(), d.getTipoDocumentoRelacionado() == null ? null : d.getTipoDocumentoRelacionado().name()); }
    private TipoDocumentoPersona parseTipoRelacionado(String value) { if (value == null || value.isBlank()) return null; try { return TipoDocumentoPersona.valueOf(value.trim().toUpperCase(Locale.ROOT)); } catch (IllegalArgumentException ex) { throw new InvalidEntryException("Tipo de documento privado inválido"); } }
    private boolean esPdf(MultipartFile archivo) { String nombre = Objects.requireNonNullElse(archivo.getOriginalFilename(), "").toLowerCase(Locale.ROOT); return nombre.endsWith(".pdf") || "application/pdf".equalsIgnoreCase(archivo.getContentType()); }
    public record Archivo(Resource recurso, String nombre, String tipoContenido) {}
}
