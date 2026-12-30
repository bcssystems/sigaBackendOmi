package com.bcsystems.siga.controller;

import com.bcsystems.siga.dto.CompendioActualizarRequest;
import com.bcsystems.siga.service.CompendioService;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/v1/rh/compendio")
public class CompendioController {
    private final CompendioService service;
    public CompendioController(CompendioService service) { this.service = service; }

    @GetMapping @PreAuthorize("hasAuthority('RH_COMPENDIO_VER')") public Object listar(Authentication a, @RequestParam(defaultValue = "false") boolean todas) { return service.listar(a.getName(), todas && tiene(a, "RH_COMPENDIO_ADMIN")); }
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE) @PreAuthorize("hasAuthority('RH_COMPENDIO_ADMIN')")
    public Object subir(Authentication a, @RequestParam String titulo, @RequestParam String categoria, @RequestParam(required = false, defaultValue = "") String descripcion, @RequestParam(defaultValue = "false") boolean requiereLectura, @RequestParam(defaultValue = "false") boolean requiereFirma, @RequestParam(required = false) String tipoDocumentoRelacionado, @RequestPart("archivo") MultipartFile archivo) { return service.subir(a.getName(), titulo, categoria, descripcion, requiereLectura, requiereFirma, tipoDocumentoRelacionado, archivo); }
    @PutMapping("/{id}") @PreAuthorize("hasAuthority('RH_COMPENDIO_ADMIN')") public Object actualizar(Authentication a, @PathVariable Integer id, @RequestBody CompendioActualizarRequest body) { return service.actualizar(a.getName(), id, body); }
    @DeleteMapping("/{id}") @PreAuthorize("hasAuthority('RH_COMPENDIO_ADMIN')") public ResponseEntity<Void> eliminar(@PathVariable Integer id) { service.eliminar(id); return ResponseEntity.noContent().build(); }
    @PostMapping(value = "/{id}/reemplazar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE) @PreAuthorize("hasAuthority('RH_COMPENDIO_ADMIN')")
    public Object reemplazar(Authentication a, @PathVariable Integer id, @RequestParam(required = false) String titulo, @RequestParam(required = false) String categoria, @RequestParam(required = false, defaultValue = "") String descripcion, @RequestParam(defaultValue = "false") boolean requiereLectura, @RequestParam(defaultValue = "false") boolean requiereFirma, @RequestParam(required = false) String tipoDocumentoRelacionado, @RequestPart("archivo") MultipartFile archivo) { return service.reemplazar(a.getName(), id, titulo, categoria, descripcion, requiereLectura, requiereFirma, tipoDocumentoRelacionado, archivo); }
    @GetMapping("/{id}/historial") @PreAuthorize("hasAuthority('RH_COMPENDIO_VER')") public Object historial(@PathVariable Integer id) { return service.historial(id); }
    @GetMapping("/{id}/descarga") @PreAuthorize("hasAuthority('RH_COMPENDIO_VER')")
    public ResponseEntity<Resource> descargar(@PathVariable Integer id) { var file = service.descargar(id); MediaType type; try { type = MediaType.parseMediaType(file.tipoContenido()); } catch (Exception ex) { type = MediaType.APPLICATION_OCTET_STREAM; } return ResponseEntity.ok().contentType(type).header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(file.nombre(), StandardCharsets.UTF_8).build().toString()).body(file.recurso()); }
    private boolean tiene(Authentication authentication, String authority) { return authentication.getAuthorities().stream().anyMatch(a -> authority.equals(a.getAuthority())); }
}
