package com.bcsystems.siga.controller;

import com.bcsystems.siga.dto.ConfirmarFirmaRequest;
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
    public Object subir(Authentication a, @RequestParam String titulo, @RequestParam String categoria, @RequestParam(required = false, defaultValue = "") String descripcion, @RequestParam(defaultValue = "false") boolean requiereLectura, @RequestParam(defaultValue = "false") boolean requiereFirma, @RequestPart("archivo") MultipartFile archivo) { return service.subir(a.getName(), titulo, categoria, descripcion, requiereLectura, requiereFirma, archivo); }
    @PutMapping("/{id}") @PreAuthorize("hasAuthority('RH_COMPENDIO_ADMIN')") public Object actualizar(Authentication a, @PathVariable Integer id, @RequestBody CompendioActualizarRequest body) { return service.actualizar(a.getName(), id, body); }
    @DeleteMapping("/{id}") @PreAuthorize("hasAuthority('RH_COMPENDIO_ADMIN')") public ResponseEntity<Void> eliminar(@PathVariable Integer id) { service.eliminar(id); return ResponseEntity.noContent().build(); }
    @GetMapping("/{id}/descarga") @PreAuthorize("hasAuthority('RH_COMPENDIO_VER')")
    public ResponseEntity<Resource> descargar(@PathVariable Integer id) { var file = service.descargar(id); MediaType type; try { type = MediaType.parseMediaType(file.tipoContenido()); } catch (Exception ex) { type = MediaType.APPLICATION_OCTET_STREAM; } return ResponseEntity.ok().contentType(type).header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(file.nombre(), StandardCharsets.UTF_8).build().toString()).body(file.recurso()); }
    @PostMapping("/{id}/firma/solicitar") @PreAuthorize("hasAuthority('RH_COMPENDIO_FIRMAR')") public Object solicitar(Authentication a, @PathVariable Integer id, jakarta.servlet.http.HttpServletRequest request) { return service.solicitarFirma(a.getName(), id, request.getRemoteAddr(), request.getHeader("User-Agent")); }
    @PostMapping("/{id}/firma/confirmar") @PreAuthorize("hasAuthority('RH_COMPENDIO_FIRMAR')") public Object confirmar(Authentication a, @PathVariable Integer id, @RequestBody ConfirmarFirmaRequest body) { return service.confirmarFirma(a.getName(), id, body.otp()); }

    private boolean tiene(Authentication authentication, String authority) { return authentication.getAuthorities().stream().anyMatch(a -> authority.equals(a.getAuthority())); }
}
