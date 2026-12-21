package com.bcsystems.siga.controller;

import com.bcsystems.siga.domain.CorreoCuenta;
import com.bcsystems.siga.dto.*;
import com.bcsystems.siga.domain.en.AccionAuditoria;
import com.bcsystems.siga.mail.CorreoCuentaService;
import com.bcsystems.siga.mail.IonosMailClient;
import com.bcsystems.siga.service.AuditoriaService;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/v1/correo")
public class CorreoController {
    private final CorreoCuentaService cuentaService;
    private final IonosMailClient mailClient;
    private final AuditoriaService auditoriaService;

    public CorreoController(CorreoCuentaService cuentaService, IonosMailClient mailClient, AuditoriaService auditoriaService) {
        this.cuentaService = cuentaService;
        this.mailClient = mailClient;
        this.auditoriaService = auditoriaService;
    }

    @GetMapping("/cuenta")
    @PreAuthorize("hasAuthority('CORREOS_VER')")
    public CorreoCuentaResponse cuenta(Authentication authentication) { return cuentaService.respuesta(authentication.getName()); }

    @GetMapping("/resumen")
    @PreAuthorize("hasAuthority('CORREOS_VER')")
    public CorreoResumenResponse resumen(Authentication authentication) {
        Credenciales c = credenciales(authentication);
        var summary = mailClient.resumen(c.correo(), c.password());
        return new CorreoResumenResponse(summary.pendientes(), summary.total());
    }

    @GetMapping("/carpetas")
    @PreAuthorize("hasAuthority('CORREOS_VER')")
    public List<CorreoCarpetaResponse> carpetas(Authentication authentication) {
        Credenciales c = credenciales(authentication);
        return mailClient.carpetas(c.correo(), c.password()).stream().map(f -> new CorreoCarpetaResponse(f.nombre(), f.etiqueta(), f.mensajes(), f.noLeidos(), f.sistema())).toList();
    }

    @GetMapping("/mensajes")
    @PreAuthorize("hasAuthority('CORREOS_VER')")
    public CorreoPaginaResponse mensajes(Authentication authentication,
                                         @RequestParam(defaultValue = "INBOX") String carpeta,
                                         @RequestParam(defaultValue = "0") int pagina,
                                         @RequestParam(defaultValue = "25") int tamano,
                                         @RequestParam(required = false) String buscar) {
        Credenciales c = credenciales(authentication);
        var page = mailClient.mensajes(c.correo(), c.password(), carpeta, pagina, tamano, buscar);
        return new CorreoPaginaResponse(page.contenido().stream().map(m -> new CorreoMensajeResumen(m.uid(), m.carpeta(), m.remitente(), m.remitenteNombre(), m.para(), m.asunto(), m.fecha(), m.leido(), m.tieneAdjuntos(), m.vistaPrevia())).toList(), page.pagina(), page.tamano(), page.hayMas());
    }

    @GetMapping("/mensajes/{uid}")
    @PreAuthorize("hasAuthority('CORREOS_VER')")
    public CorreoMensajeResponse mensaje(Authentication authentication, @PathVariable long uid, @RequestParam(defaultValue = "INBOX") String carpeta) {
        Credenciales c = credenciales(authentication);
        var m = mailClient.mensaje(c.correo(), c.password(), carpeta, uid, true);
        registrar(authentication, "Mensaje leído: " + m.asunto());
        return toResponse(m);
    }

    @PatchMapping("/mensajes/{uid}/leido")
    @PreAuthorize("hasAuthority('CORREOS_VER')")
    public ResponseEntity<Void> leido(Authentication authentication, @PathVariable long uid, @RequestParam(defaultValue = "true") boolean valor, @RequestParam(defaultValue = "INBOX") String carpeta) {
        Credenciales c = credenciales(authentication);
        mailClient.marcarLeido(c.correo(), c.password(), carpeta, uid, valor);
        registrar(authentication, (valor ? "Mensaje marcado como leído" : "Mensaje marcado como no leído"));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/mensajes/{uid}/mover")
    @PreAuthorize("hasAuthority('CORREOS_VER')")
    public ResponseEntity<Void> mover(Authentication authentication, @PathVariable long uid, @RequestParam String destino, @RequestParam(defaultValue = "INBOX") String carpeta) {
        Credenciales c = credenciales(authentication);
        mailClient.mover(c.correo(), c.password(), carpeta, uid, destino);
        registrar(authentication, "Mensaje movido a carpeta " + destino);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/mensajes/{uid}")
    @PreAuthorize("hasAuthority('CORREOS_VER')")
    public ResponseEntity<Void> eliminar(Authentication authentication, @PathVariable long uid, @RequestParam(defaultValue = "INBOX") String carpeta) {
        Credenciales c = credenciales(authentication);
        mailClient.eliminar(c.correo(), c.password(), carpeta, uid);
        registrar(authentication, "Mensaje eliminado");
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/mensajes/{uid}/adjuntos/{adjuntoId}")
    @PreAuthorize("hasAuthority('CORREOS_VER')")
    public ResponseEntity<ByteArrayResource> adjunto(Authentication authentication, @PathVariable long uid, @PathVariable String adjuntoId, @RequestParam(defaultValue = "INBOX") String carpeta) {
        Credenciales c = credenciales(authentication);
        var file = mailClient.adjunto(c.correo(), c.password(), carpeta, uid, adjuntoId);
        registrar(authentication, "Adjunto descargado");
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.tipo())).header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(file.nombre(), StandardCharsets.UTF_8).build().toString()).body(new ByteArrayResource(file.datos()));
    }

    @PostMapping(value = "/enviar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('CORREOS_ENVIAR')")
    public ResponseEntity<Void> enviar(Authentication authentication,
                                       @RequestParam String para,
                                       @RequestParam(required = false, defaultValue = "") String cc,
                                       @RequestParam(required = false, defaultValue = "") String cco,
                                       @RequestParam(required = false, defaultValue = "") String asunto,
                                       @RequestParam(required = false, defaultValue = "") String cuerpo,
                                       @RequestParam(value = "archivos", required = false) List<MultipartFile> archivos) {
        Credenciales c = credenciales(authentication);
        mailClient.enviar(c.correo(), c.password(), new IonosMailClient.CorreoEnvio(para, cc, cco, asunto, cuerpo, archivos));
        registrar(authentication, "Correo enviado a: " + resumir(para));
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/borradores", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('CORREOS_ENVIAR')")
    public ResponseEntity<Void> borrador(Authentication authentication,
                                          @RequestParam(required = false, defaultValue = "") String para,
                                          @RequestParam(required = false, defaultValue = "") String cc,
                                          @RequestParam(required = false, defaultValue = "") String cco,
                                          @RequestParam(required = false, defaultValue = "") String asunto,
                                          @RequestParam(required = false, defaultValue = "") String cuerpo,
                                          @RequestParam(value = "archivos", required = false) List<MultipartFile> archivos) {
        Credenciales c = credenciales(authentication);
        mailClient.guardarBorrador(c.correo(), c.password(), new IonosMailClient.CorreoEnvio(para, cc, cco, asunto, cuerpo, archivos));
        registrar(authentication, "Borrador guardado");
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/mensajes/{uid}/responder", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('CORREOS_ENVIAR')")
    public ResponseEntity<Void> responder(Authentication authentication, @PathVariable long uid, @RequestParam(defaultValue = "INBOX") String carpeta, @RequestParam String cuerpo, @RequestParam(defaultValue = "false") boolean todos, @RequestParam(value = "archivos", required = false) List<MultipartFile> archivos) {
        Credenciales c = credenciales(authentication);
        var original = mailClient.mensaje(c.correo(), c.password(), carpeta, uid, false);
        String para = original.remitente();
        if (todos && !original.para().isBlank()) para += "," + original.para();
        String asunto = original.asunto().toLowerCase().startsWith("re:") ? original.asunto() : "Re: " + original.asunto();
        String cuerpoFinal = cuerpo + "\n\n--- Mensaje original ---\n" + original.cuerpo();
        mailClient.enviar(c.correo(), c.password(), new IonosMailClient.CorreoEnvio(para, "", "", asunto, cuerpoFinal, archivos));
        registrar(authentication, "Respuesta enviada");
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/mensajes/{uid}/reenviar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('CORREOS_ENVIAR')")
    public ResponseEntity<Void> reenviar(Authentication authentication, @PathVariable long uid, @RequestParam(defaultValue = "INBOX") String carpeta, @RequestParam String para, @RequestParam(defaultValue = "") String cuerpo, @RequestParam(value = "archivos", required = false) List<MultipartFile> archivos) {
        Credenciales c = credenciales(authentication);
        var original = mailClient.mensaje(c.correo(), c.password(), carpeta, uid, false);
        String asunto = original.asunto().toLowerCase().startsWith("fwd:") ? original.asunto() : "Fwd: " + original.asunto();
        String cuerpoFinal = cuerpo + "\n\n--- Mensaje reenviado ---\nDe: " + original.remitente() + "\nAsunto: " + original.asunto() + "\n\n" + original.cuerpo();
        mailClient.enviar(c.correo(), c.password(), new IonosMailClient.CorreoEnvio(para, "", "", asunto, cuerpoFinal, archivos));
        registrar(authentication, "Correo reenviado");
        return ResponseEntity.noContent().build();
    }

    private Credenciales credenciales(Authentication auth) { CorreoCuenta cuenta = cuentaService.cuentaDe(auth.getName()); return new Credenciales(cuenta.getCorreo(), cuentaService.passwordDe(cuenta)); }
    private CorreoMensajeResponse toResponse(IonosMailClient.MailMessage m) { return new CorreoMensajeResponse(m.uid(), m.carpeta(), m.remitente(), m.remitenteNombre(), m.para(), m.cc(), m.asunto(), m.fecha(), m.leido(), m.cuerpo(), m.adjuntos().stream().map(a -> new CorreoAdjuntoResponse(a.id(), a.nombre(), a.tipo(), a.tamano())).toList()); }
    private void registrar(Authentication auth, String detalle) { auditoriaService.registrar("CORREO", null, AccionAuditoria.ACTUALIZACION.name(), auth.getName(), detalle); }
    private String resumir(String text) { return text == null ? "" : text.length() > 180 ? text.substring(0, 180) : text; }
    private record Credenciales(String correo, String password) {}
}
