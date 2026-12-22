package com.bcsystems.siga.controller;

import com.bcsystems.siga.dto.*;
import com.bcsystems.siga.service.RhService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/rh")
public class RhController {
    private final RhService service;
    public RhController(RhService service) { this.service = service; }

    @GetMapping("/areas") @PreAuthorize("hasAuthority('RH_ORGANIZACION_VER')") public Object areas() { return service.listarAreas(); }
    @PostMapping("/areas") @PreAuthorize("hasAuthority('RH_ORGANIZACION_ADMIN')") public Object crearArea(@RequestBody AreaOrganizacionalRequest r) { return ResponseEntity.status(HttpStatus.CREATED).body(service.guardarArea(null, r)); }
    @PutMapping("/areas/{id}") @PreAuthorize("hasAuthority('RH_ORGANIZACION_ADMIN')") public Object editarArea(@PathVariable Integer id, @RequestBody AreaOrganizacionalRequest r) { return service.guardarArea(id, r); }
    @DeleteMapping("/areas/{id}") @PreAuthorize("hasAuthority('RH_ORGANIZACION_ADMIN')") public ResponseEntity<Void> eliminarArea(@PathVariable Integer id) { service.eliminarArea(id); return ResponseEntity.noContent().build(); }

    @GetMapping("/puestos") @PreAuthorize("hasAuthority('RH_ORGANIZACION_VER')") public Object puestos() { return service.listarPuestos(); }
    @PostMapping("/puestos") @PreAuthorize("hasAuthority('RH_ORGANIZACION_ADMIN')") public Object crearPuesto(@RequestBody PuestoRequest r) { return ResponseEntity.status(HttpStatus.CREATED).body(service.guardarPuesto(null, r)); }
    @PutMapping("/puestos/{id}") @PreAuthorize("hasAuthority('RH_ORGANIZACION_ADMIN')") public Object editarPuesto(@PathVariable Integer id, @RequestBody PuestoRequest r) { return service.guardarPuesto(id, r); }

    @GetMapping("/organizacion") @PreAuthorize("hasAuthority('RH_ORGANIZACION_VER')") public Object organizacion() { return service.listarOrganizacion(); }
    @PostMapping("/organizacion") @PreAuthorize("hasAuthority('RH_ORGANIZACION_ADMIN')") public Object asignarOrganizacion(@RequestBody OrganizacionPersonaRequest r) { return service.asignarOrganizacion(r); }

    @GetMapping("/flujos") @PreAuthorize("hasAuthority('RH_FLUJOS_VER')") public Object flujos() { return service.listarFlujos(); }
    @PostMapping("/flujos") @PreAuthorize("hasAuthority('RH_FLUJOS_ADMIN')") public Object crearFlujo(@RequestBody FlujoAprobacionRequest r) { return ResponseEntity.status(HttpStatus.CREATED).body(service.guardarFlujo(null, r)); }
    @PutMapping("/flujos/{id}") @PreAuthorize("hasAuthority('RH_FLUJOS_ADMIN')") public Object editarFlujo(@PathVariable Integer id, @RequestBody FlujoAprobacionRequest r) { return service.guardarFlujo(id, r); }
    @DeleteMapping("/flujos/{id}") @PreAuthorize("hasAuthority('RH_FLUJOS_ADMIN')") public ResponseEntity<Void> eliminarFlujo(@PathVariable Integer id) { service.eliminarFlujo(id); return ResponseEntity.noContent().build(); }

    @GetMapping("/solicitudes") @PreAuthorize("hasAuthority('RH_SOLICITUDES_VER')") public Object solicitudes(Authentication a, @RequestParam(defaultValue = "false") boolean todas) { return service.listarSolicitudes(a.getName(), todas && tiene(a, "RH_SOLICITUDES_ADMIN")); }
    @PostMapping("/solicitudes") @PreAuthorize("hasAuthority('RH_SOLICITUDES_CREAR')") public Object crearSolicitud(Authentication a, @RequestBody SolicitudRhRequest r) { return ResponseEntity.status(HttpStatus.CREATED).body(service.crearSolicitud(a.getName(), r)); }
    @PostMapping("/solicitudes/{id}/aprobar") @PreAuthorize("hasAuthority('RH_SOLICITUDES_APROBAR')") public Object aprobar(Authentication a, @PathVariable Integer id, @RequestBody(required = false) AprobacionRequest r) { return service.responderSolicitud(a.getName(), id, true, r == null ? null : r.comentario()); }
    @PostMapping("/solicitudes/{id}/rechazar") @PreAuthorize("hasAuthority('RH_SOLICITUDES_APROBAR')") public Object rechazar(Authentication a, @PathVariable Integer id, @RequestBody(required = false) AprobacionRequest r) { return service.responderSolicitud(a.getName(), id, false, r == null ? null : r.comentario()); }
    @PostMapping("/solicitudes/{id}/cancelar") @PreAuthorize("hasAuthority('RH_SOLICITUDES_CREAR')") public Object cancelar(Authentication a, @PathVariable Integer id) { return service.cancelarSolicitud(a.getName(), id); }

    @GetMapping("/horas-extras") @PreAuthorize("hasAuthority('RH_HORAS_EXTRAS_VER')") public Object horasExtras(Authentication a, @RequestParam(defaultValue = "false") boolean todas) { return service.listarHorasExtras(a.getName(), todas && (tiene(a, "RH_HORAS_EXTRAS_ADMIN") || tiene(a, "RH_HORAS_EXTRAS_APROBAR"))); }
    @PostMapping("/horas-extras") @PreAuthorize("hasAuthority('RH_HORAS_EXTRAS_CREAR')") public Object crearHoraExtra(Authentication a, @RequestBody HoraExtraRequest r) { return ResponseEntity.status(HttpStatus.CREATED).body(service.crearHoraExtra(a.getName(), r)); }
    @PostMapping("/horas-extras/{id}/aprobar") @PreAuthorize("hasAuthority('RH_HORAS_EXTRAS_APROBAR')") public Object aprobarHoraExtra(Authentication a, @PathVariable Integer id) { return service.responderHoraExtra(a.getName(), id, true); }
    @PostMapping("/horas-extras/{id}/rechazar") @PreAuthorize("hasAuthority('RH_HORAS_EXTRAS_APROBAR')") public Object rechazarHoraExtra(Authentication a, @PathVariable Integer id) { return service.responderHoraExtra(a.getName(), id, false); }

    private boolean tiene(Authentication authentication, String authority) {
        return authentication.getAuthorities().stream().anyMatch(a -> authority.equals(a.getAuthority()));
    }
}
