package com.bcsystems.siga.controller;

import com.bcsystems.siga.dto.PersonaDocumentoResponse;
import com.bcsystems.siga.dto.TipoDocumentoPersonaResponse;
import com.bcsystems.siga.service.PersonaDocumentoService;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/v1/personas")
public class PersonaDocumentoController {
    private final PersonaDocumentoService service;

    public PersonaDocumentoController(PersonaDocumentoService service) { this.service = service; }

    @GetMapping("/documentos/tipos")
    @PreAuthorize("hasAuthority('PERSONAS_DOCUMENTOS_VER') or hasAuthority('RH_COMPENDIO_FIRMAR')")
    public ResponseEntity<List<TipoDocumentoPersonaResponse>> tipos() { return ResponseEntity.ok(service.tipos()); }

    @GetMapping("/{personaId}/documentos")
    @PreAuthorize("hasAuthority('PERSONAS_DOCUMENTOS_VER') or hasAuthority('RH_COMPENDIO_FIRMAR')")
    public ResponseEntity<List<PersonaDocumentoResponse>> listar(@PathVariable Integer personaId) { return ResponseEntity.ok(service.listar(personaId)); }

    @PostMapping(value = "/{personaId}/documentos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('PERSONAS_DOCUMENTOS_SUBIR') or hasAuthority('RH_COMPENDIO_FIRMAR')")
    public ResponseEntity<PersonaDocumentoResponse> subir(@PathVariable Integer personaId,
                                                          @RequestParam String tipo,
                                                          @RequestPart("archivo") MultipartFile archivo) {
        return ResponseEntity.ok(service.subir(personaId, tipo, archivo));
    }

    @PostMapping(value = "/{personaId}/documentos/{tipo}/firmar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('PERSONAS_DOCUMENTOS_SUBIR') or hasAuthority('RH_COMPENDIO_FIRMAR')")
    public ResponseEntity<PersonaDocumentoResponse> firmar(@PathVariable Integer personaId, @PathVariable String tipo,
                                                            @RequestPart("firma") MultipartFile firma, jakarta.servlet.http.HttpServletRequest request) {
        return ResponseEntity.ok(service.firmar(personaId, tipo, firma, request.getRemoteAddr(), request.getHeader("User-Agent")));
    }

    @GetMapping("/{personaId}/documentos/{tipo}/descarga")
    @PreAuthorize("hasAuthority('PERSONAS_DOCUMENTOS_VER') or hasAuthority('RH_COMPENDIO_FIRMAR')")
    public ResponseEntity<Resource> descargar(@PathVariable Integer personaId, @PathVariable String tipo) {
        PersonaDocumentoService.DocumentoArchivo archivo = service.descargar(personaId, tipo);
        MediaType mediaType;
        try { mediaType = MediaType.parseMediaType(archivo.tipoContenido()); }
        catch (Exception ex) { mediaType = MediaType.APPLICATION_OCTET_STREAM; }
        return ResponseEntity.ok().contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(archivo.nombre(), StandardCharsets.UTF_8).build().toString())
                .body(archivo.recurso());
    }

    @DeleteMapping("/{personaId}/documentos/{tipo}")
    @PreAuthorize("hasAuthority('PERSONAS_DOCUMENTOS_ELIMINAR')")
    public ResponseEntity<Void> eliminar(@PathVariable Integer personaId, @PathVariable String tipo) {
        service.eliminar(personaId, tipo);
        return ResponseEntity.noContent().build();
    }
}
