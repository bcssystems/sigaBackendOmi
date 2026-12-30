package com.bcsystems.siga.service.impl;

import com.bcsystems.siga.domain.Persona;
import com.bcsystems.siga.domain.PersonaDocumento;
import com.bcsystems.siga.domain.CompendioDocumento;
import com.bcsystems.siga.domain.DocumentoFirma;
import com.bcsystems.siga.domain.en.AccionAuditoria;
import com.bcsystems.siga.domain.en.EstadoFirmaDocumento;
import com.bcsystems.siga.domain.en.TipoDocumentoPersona;
import com.bcsystems.siga.dto.PersonaDocumentoResponse;
import com.bcsystems.siga.dto.TipoDocumentoPersonaResponse;
import com.bcsystems.siga.exception.InvalidEntryException;
import com.bcsystems.siga.exception.NotFoundException;
import com.bcsystems.siga.repository.PersonaDocumentoRepository;
import com.bcsystems.siga.repository.PersonaRepository;
import com.bcsystems.siga.repository.CompendioDocumentoRepository;
import com.bcsystems.siga.repository.DocumentoFirmaRepository;
import com.bcsystems.siga.service.AuditoriaService;
import com.bcsystems.siga.service.PersonaDocumentoService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;
import com.itextpdf.io.image.ImageDataFactory;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Image;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.Canvas;

@Service
public class PersonaDocumentoServiceImpl implements PersonaDocumentoService {
    private static final long MAX_SIZE = 15L * 1024L * 1024L;
    private static final List<String> EXTENSIONES = List.of("pdf", "jpg", "jpeg", "png", "webp", "heic", "doc", "docx", "xls", "xlsx");

    private final PersonaRepository personaRepository;
    private final PersonaDocumentoRepository documentoRepository;
    private final CompendioDocumentoRepository compendioRepository;
    private final DocumentoFirmaRepository firmaRepository;
    private final AuditoriaService auditoriaService;
    private final Path privateRoot;

    public PersonaDocumentoServiceImpl(PersonaRepository personaRepository,
                                       PersonaDocumentoRepository documentoRepository,
                                       CompendioDocumentoRepository compendioRepository,
                                       DocumentoFirmaRepository firmaRepository,
                                       AuditoriaService auditoriaService,
                                       @Value("${app.upload.private-dir:./uploads/privados}") String uploadDir) {
        this.personaRepository = personaRepository;
        this.documentoRepository = documentoRepository;
        this.compendioRepository = compendioRepository;
        this.firmaRepository = firmaRepository;
        this.auditoriaService = auditoriaService;
        this.privateRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @Override
    public List<TipoDocumentoPersonaResponse> tipos() {
        return TipoDocumentoPersona.valores().stream()
                .map(t -> new TipoDocumentoPersonaResponse(t.name(), t.getEtiqueta(), t.isOpcional()))
                .toList();
    }

    @Override
    public List<PersonaDocumentoResponse> listar(Integer personaId) {
        Persona persona = validarPersona(personaId);
        var existentes = documentoRepository.findByPersonaIdPersonaOrderByTipoAsc(personaId).stream()
                .collect(Collectors.toMap(PersonaDocumento::getTipo, value -> value));
        return TipoDocumentoPersona.valores().stream()
                .map(tipo -> toResponse(persona, tipo, existentes.get(tipo)))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public PersonaDocumentoResponse subir(Integer personaId, String tipoTexto, MultipartFile archivo) {
        Persona persona = validarPersona(personaId);
        TipoDocumentoPersona tipo = parseTipo(tipoTexto);
        CompendioDocumento vinculado = compendioRepository.findFirstByTipoDocumentoRelacionadoAndVigenteTrueAndPublicadoTrue(tipo).orElse(null);
        if (vinculado != null && Boolean.TRUE.equals(vinculado.getRequiereFirma())) {
            throw new InvalidEntryException("Este documento se firma desde el botón 'Firmar documento'");
        }
        validarArchivo(archivo);

        Path destino = null;
        boolean completado = false;
        try {
            Path carpeta = privateRoot.resolve(Paths.get("personas", String.valueOf(personaId), tipo.name().toLowerCase(Locale.ROOT))).normalize();
            if (!carpeta.startsWith(privateRoot)) throw new InvalidEntryException("Ruta de documentos inválida");
            Files.createDirectories(carpeta);

            String extension = extension(archivo.getOriginalFilename(), archivo.getContentType());
            String nombreGuardado = UUID.randomUUID() + (extension.isBlank() ? "" : "." + extension);
            destino = carpeta.resolve(nombreGuardado).normalize();
            Files.copy(archivo.getInputStream(), destino, StandardCopyOption.REPLACE_EXISTING);
            if (!contenidoCompatible(destino, extension)) {
                Files.deleteIfExists(destino);
                throw new InvalidEntryException("El contenido del archivo no coincide con su formato");
            }

            PersonaDocumento documento = documentoRepository.findByPersonaIdPersonaAndTipo(personaId, tipo)
                    .orElse(PersonaDocumento.builder().persona(persona).tipo(tipo).build());
            String rutaAnterior = documento.getRutaPrivada();
            documento.setRutaPrivada(privateRoot.relativize(destino).toString().replace('\\', '/'));
            documento.setNombreArchivo(nombreOriginal(archivo.getOriginalFilename(), tipo));
            documento.setTipoContenido(tipoContenido(archivo));
            documento.setTamano(archivo.getSize());
            documento.setFechaActualizacion(LocalDateTime.now());
            documento.setActualizadoPor(usuarioActual());
            documento = documentoRepository.save(documento);

            borrarArchivo(rutaAnterior);
            auditoriaService.registrar("PERSONA_DOCUMENTO", personaId,
                    rutaAnterior == null ? AccionAuditoria.CREACION.name() : AccionAuditoria.ACTUALIZACION.name(),
                    usuarioActual(), tipo.getEtiqueta() + " cargado para " + persona.getNombre() + " " + persona.getApellido());
            completado = true;
            return toResponse(documento);
        } catch (IOException ex) {
            borrarArchivoNuevo(destino, completado);
            throw new RuntimeException("No se pudo guardar el documento: " + ex.getMessage(), ex);
        } catch (RuntimeException ex) {
            borrarArchivoNuevo(destino, completado);
            throw ex;
        }
    }

    @Override
    @Transactional
    public PersonaDocumentoResponse firmar(Integer personaId, String tipoTexto, MultipartFile firmaImagen, String ip, String userAgent) {
        Persona persona = validarPersona(personaId);
        TipoDocumentoPersona tipo = parseTipo(tipoTexto);
        if (firmaImagen == null || firmaImagen.isEmpty()) throw new InvalidEntryException("Dibuja tu firma antes de continuar");
        if (firmaImagen.getSize() > 2L * 1024L * 1024L) throw new InvalidEntryException("La imagen de la firma no puede superar 2 MB");

        CompendioDocumento compendio = compendioRepository
                .findFirstByTipoDocumentoRelacionadoAndVigenteTrueAndPublicadoTrue(tipo)
                .orElseThrow(() -> new InvalidEntryException("No hay un documento institucional vigente para firmar"));
        if (!Boolean.TRUE.equals(compendio.getRequiereFirma())) throw new InvalidEntryException("Este documento no requiere firma");
        if (!"application/pdf".equalsIgnoreCase(compendio.getTipoContenido())) {
            throw new InvalidEntryException("Los documentos firmables deben estar en formato PDF");
        }

        Path fuente = rutaSegura(compendio.getRutaPrivada());
        if (!Files.isReadable(fuente)) throw new NotFoundException("Archivo institucional no encontrado");
        Path carpeta = privateRoot.resolve(Paths.get("personas", String.valueOf(personaId), tipo.name().toLowerCase(Locale.ROOT))).normalize();
        if (!carpeta.startsWith(privateRoot)) throw new InvalidEntryException("Ruta de documentos inválida");
        Path firmaPath = carpeta.resolve("firma-" + UUID.randomUUID() + ".png").normalize();
        Path firmadoPath = carpeta.resolve("documento-firmado-v" + compendio.getVersion() + "-" + UUID.randomUUID() + ".pdf").normalize();
        String rutaAnterior = null;
        try {
            Files.createDirectories(carpeta);
            Files.copy(firmaImagen.getInputStream(), firmaPath, StandardCopyOption.REPLACE_EXISTING);
            estamparFirma(fuente, firmadoPath, firmaPath, persona, compendio);

            PersonaDocumento documento = documentoRepository.findByPersonaIdPersonaAndTipo(personaId, tipo)
                    .orElse(PersonaDocumento.builder().persona(persona).tipo(tipo).build());
            rutaAnterior = documento.getRutaPrivada();
            documento.setRutaPrivada(privateRoot.relativize(firmadoPath).toString().replace('\\', '/'));
            documento.setNombreArchivo(tipo.name().toLowerCase(Locale.ROOT) + "-firmado-v" + compendio.getVersion() + ".pdf");
            documento.setTipoContenido("application/pdf");
            documento.setTamano(Files.size(firmadoPath));
            documento.setFechaActualizacion(LocalDateTime.now());
            documento.setActualizadoPor(usuarioActual());
            documento = documentoRepository.save(documento);

            DocumentoFirma firma = firmaRepository.findByDocumentoIdDocumentoAndPersonaIdPersona(compendio.getIdDocumento(), personaId)
                    .orElseGet(DocumentoFirma::new);
            firma.setDocumento(compendio);
            firma.setPersona(persona);
            firma.setEstado(EstadoFirmaDocumento.FIRMADO);
            firma.setOtpHash(null);
            firma.setOtpExpira(null);
            firma.setIntentos(0);
            firma.setSolicitadoEn(LocalDateTime.now());
            firma.setFirmadoEn(LocalDateTime.now());
            firma.setHashDocumento(compendio.getHashArchivo());
            firma.setFirmaImagenRuta(privateRoot.relativize(firmaPath).toString().replace('\\', '/'));
            firma.setDocumentoFirmadoRuta(privateRoot.relativize(firmadoPath).toString().replace('\\', '/'));
            firma.setHashDocumentoFirmado(hash(firmadoPath));
            firma.setIp(ip);
            firma.setUserAgent(userAgent);
            firmaRepository.save(firma);

            borrarArchivo(rutaAnterior);
            auditoriaService.registrar("DOCUMENTO_FIRMA", compendio.getIdDocumento(), AccionAuditoria.CREACION.name(), usuarioActual(), "Documento firmado: " + compendio.getTitulo());
            return toResponse(documento);
        } catch (IOException ex) {
            borrarArchivoNuevo(firmadoPath, false);
            borrarArchivoNuevo(firmaPath, false);
            throw new RuntimeException("No se pudo generar el documento firmado: " + ex.getMessage(), ex);
        }
    }

    @Override
    public DocumentoArchivo descargar(Integer personaId, String tipoTexto) {
        validarPersona(personaId);
        TipoDocumentoPersona tipo = parseTipo(tipoTexto);
        PersonaDocumento documento = documentoRepository.findByPersonaIdPersonaAndTipo(personaId, tipo)
                .orElseThrow(() -> new NotFoundException("Documento no encontrado"));
        Path archivo = rutaSegura(documento.getRutaPrivada());
        Resource recurso = new FileSystemResource(archivo);
        if (!recurso.exists() || !recurso.isReadable()) throw new NotFoundException("Archivo del documento no encontrado");
        return new DocumentoArchivo(recurso, documento.getNombreArchivo(), documento.getTipoContenido());
    }

    @Override
    @Transactional
    public void eliminar(Integer personaId, String tipoTexto) {
        Persona persona = validarPersona(personaId);
        TipoDocumentoPersona tipo = parseTipo(tipoTexto);
        PersonaDocumento documento = documentoRepository.findByPersonaIdPersonaAndTipo(personaId, tipo)
                .orElseThrow(() -> new NotFoundException("Documento no encontrado"));
        borrarArchivo(documento.getRutaPrivada());
        documentoRepository.delete(documento);
        auditoriaService.registrar("PERSONA_DOCUMENTO", personaId, AccionAuditoria.ELIMINACION.name(), usuarioActual(),
                tipo.getEtiqueta() + " eliminado para " + persona.getNombre() + " " + persona.getApellido());
    }

    private Persona validarPersona(Integer id) {
        Persona persona = personaRepository.findById(id).orElseThrow(() -> new NotFoundException("Usuario no encontrado con id: " + id));
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean expedienteAdmin = auth != null && auth.getAuthorities().stream().anyMatch(a ->
                "PERSONAS_DOCUMENTOS_VER".equals(a.getAuthority()) || "PERSONAS_DOCUMENTOS_SUBIR".equals(a.getAuthority()));
        if (!expedienteAdmin && (auth == null || persona.getUsuario() == null || !persona.getUsuario().equalsIgnoreCase(auth.getName()))) {
            throw new InvalidEntryException("Solo puedes gestionar tu propio expediente");
        }
        return persona;
    }

    private TipoDocumentoPersona parseTipo(String value) {
        if (value == null || value.isBlank()) throw new InvalidEntryException("El tipo de documento es obligatorio");
        try { return TipoDocumentoPersona.valueOf(value.trim().toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException ex) { throw new InvalidEntryException("Tipo de documento inválido"); }
    }

    private void validarArchivo(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) throw new InvalidEntryException("Selecciona un archivo");
        if (archivo.getSize() > MAX_SIZE) throw new InvalidEntryException("El archivo no puede superar 15 MB");
        String ext = extension(archivo.getOriginalFilename(), archivo.getContentType());
        if (ext.isBlank() || !EXTENSIONES.contains(ext)) throw new InvalidEntryException("Formato no permitido. Usa PDF, imagen, Word o Excel");
    }

    private String extension(String original, String contentType) {
        String nombre = original == null ? "" : original.trim().toLowerCase(Locale.ROOT);
        int dot = nombre.lastIndexOf('.');
        if (dot >= 0 && dot < nombre.length() - 1) {
            String ext = nombre.substring(dot + 1).replaceAll("[^a-z0-9]", "");
            if (!ext.isBlank()) return ext;
        }
        return switch (contentType == null ? "" : contentType.toLowerCase(Locale.ROOT)) {
            case "application/pdf" -> "pdf";
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            default -> "";
        };
    }

    private String nombreOriginal(String original, TipoDocumentoPersona tipo) {
        String nombre = original == null ? "" : Paths.get(original).getFileName().toString().trim();
        return nombre.isBlank() ? tipo.name().toLowerCase(Locale.ROOT) : nombre.substring(0, Math.min(nombre.length(), 255));
    }

    private String tipoContenido(MultipartFile archivo) {
        String contentType = archivo.getContentType();
        return contentType == null || contentType.isBlank() ? "application/octet-stream" : contentType.split(";", 2)[0].toLowerCase(Locale.ROOT);
    }

    private boolean contenidoCompatible(Path archivo, String extension) throws IOException {
        byte[] header = new byte[12];
        int leidos;
        try (InputStream input = Files.newInputStream(archivo)) {
            leidos = input.read(header);
        }
        if (leidos < 2) return false;
        return switch (extension) {
            case "pdf" -> empiezaCon(header, leidos, new byte[]{'%', 'P', 'D', 'F'});
            case "jpg", "jpeg" -> (header[0] & 0xff) == 0xff && (header[1] & 0xff) == 0xd8;
            case "png" -> empiezaCon(header, leidos, new byte[]{(byte) 0x89, 'P', 'N', 'G'});
            case "webp" -> empiezaCon(header, leidos, new byte[]{'R', 'I', 'F', 'F'}) &&
                    header.length >= 12 && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P';
            case "heic" -> leidos >= 12 && header[4] == 'f' && header[5] == 't' && header[6] == 'y' && header[7] == 'p';
            case "doc", "xls" -> empiezaCon(header, leidos, new byte[]{(byte) 0xd0, (byte) 0xcf, 0x11, (byte) 0xe0});
            case "docx", "xlsx" -> empiezaCon(header, leidos, new byte[]{'P', 'K', 0x03, 0x04});
            default -> false;
        };
    }

    private boolean empiezaCon(byte[] contenido, int longitud, byte[] prefijo) {
        if (longitud < prefijo.length) return false;
        for (int i = 0; i < prefijo.length; i++) if (contenido[i] != prefijo[i]) return false;
        return true;
    }

    private void borrarArchivoNuevo(Path archivo, boolean completado) {
        if (completado || archivo == null) return;
        try { Files.deleteIfExists(archivo); } catch (IOException ignored) { }
    }

    private Path rutaSegura(String ruta) {
        if (ruta == null || ruta.isBlank() || ruta.startsWith("/") || ruta.contains("..")) throw new NotFoundException("Archivo no encontrado");
        Path path = privateRoot.resolve(ruta).normalize();
        if (!path.startsWith(privateRoot)) throw new NotFoundException("Archivo no encontrado");
        return path;
    }

    private void borrarArchivo(String ruta) {
        if (ruta == null || ruta.isBlank()) return;
        try { Files.deleteIfExists(rutaSegura(ruta)); } catch (IOException ignored) { }
    }

    private PersonaDocumentoResponse toResponse(PersonaDocumento d) {
        return toResponse(d.getPersona(), d.getTipo(), d);
    }

    private PersonaDocumentoResponse toResponse(Persona persona, TipoDocumentoPersona tipo, PersonaDocumento d) {
        CompendioDocumento compendio = compendioRepository
                .findFirstByTipoDocumentoRelacionadoAndVigenteTrueAndPublicadoTrue(tipo).orElse(null);
        DocumentoFirma firma = compendio == null ? null : firmaRepository
                .findByDocumentoIdDocumentoAndPersonaIdPersona(compendio.getIdDocumento(), persona.getIdPersona()).orElse(null);
        return new PersonaDocumentoResponse(
                d == null ? null : d.getIdPersonaDocumento(), persona.getIdPersona(), tipo.name(), tipo.getEtiqueta(), tipo.isOpcional(),
                d == null ? null : d.getNombreArchivo(), d == null ? null : d.getTipoContenido(), d == null || d.getTamano() == null ? 0L : d.getTamano(),
                d == null ? null : d.getFechaActualizacion(), d == null ? null : d.getActualizadoPor(),
                d == null ? null : "/api/v1/personas/" + persona.getIdPersona() + "/documentos/" + tipo.name() + "/descarga",
                compendio == null ? null : compendio.getIdDocumento(), compendio == null ? null : compendio.getTitulo(),
                compendio != null && Boolean.TRUE.equals(compendio.getRequiereFirma()), firma == null ? null : firma.getEstado().name());
    }

    private void estamparFirma(Path fuente, Path destino, Path firmaPath, Persona persona, CompendioDocumento compendio) throws IOException {
        try (PdfDocument pdf = new PdfDocument(new PdfReader(fuente.toFile()), new PdfWriter(destino.toFile()))) {
            int pageNumber = pdf.getNumberOfPages();
            var page = pdf.getPage(pageNumber);
            var pageSize = page.getPageSize();
            Image image = new Image(ImageDataFactory.create(firmaPath.toAbsolutePath().toString()))
                    .scaleToFit(180, 65).setFixedPosition(pageNumber, pageSize.getLeft() + 54, pageSize.getBottom() + 58);
            Canvas canvas = new Canvas(page, pageSize);
            canvas.add(image);
            canvas.add(new Paragraph("Firma de " + persona.getNombre() + " " + persona.getApellido() + " · " + compendio.getTitulo() + " v" + compendio.getVersion())
                    .setFontSize(7).setFixedPosition(pageSize.getLeft() + 54, pageSize.getBottom() + 45, 300));
            canvas.close();
        } catch (Exception ex) {
            if (ex instanceof IOException io) throw io;
            throw new IOException("No se pudo estampar la firma", ex);
        }
    }

    private String hash(Path path) throws IOException {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));
        } catch (Exception ex) { throw new IOException("No se pudo calcular el hash", ex); }
    }

    private String usuarioActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null ? auth.getName() : "SISTEMA";
    }
}
