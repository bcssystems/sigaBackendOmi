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

    @GetMapping("/areas") @PreAuthorize("hasAuthority('RH_ORGANIZACION_VER')") public Object areas(Authentication a, @RequestParam(defaultValue = "false") boolean todas) { return service.listarAreas(todas && tiene(a, "RH_ORGANIZACION_ADMIN")); }
    @PostMapping("/areas") @PreAuthorize("hasAuthority('RH_ORGANIZACION_ADMIN')") public Object crearArea(@RequestBody AreaOrganizacionalRequest r) { return ResponseEntity.status(HttpStatus.CREATED).body(service.guardarArea(null, r)); }
    @PutMapping("/areas/{id}") @PreAuthorize("hasAuthority('RH_ORGANIZACION_ADMIN')") public Object editarArea(@PathVariable Integer id, @RequestBody AreaOrganizacionalRequest r) { return service.guardarArea(id, r); }
    @DeleteMapping("/areas/{id}") @PreAuthorize("hasAuthority('RH_ORGANIZACION_ADMIN')") public ResponseEntity<Void> eliminarArea(@PathVariable Integer id) { service.eliminarArea(id); return ResponseEntity.noContent().build(); }
    @PutMapping("/areas/{id}/reactivar") @PreAuthorize("hasAuthority('RH_ORGANIZACION_ADMIN')") public ResponseEntity<Void> reactivarArea(@PathVariable Integer id) { service.reactivarArea(id); return ResponseEntity.noContent().build(); }

    @GetMapping("/puestos") @PreAuthorize("hasAuthority('RH_ORGANIZACION_VER')") public Object puestos(Authentication a, @RequestParam(defaultValue = "false") boolean todas) { return service.listarPuestos(todas && tiene(a, "RH_ORGANIZACION_ADMIN")); }
    @PostMapping("/puestos") @PreAuthorize("hasAuthority('RH_ORGANIZACION_ADMIN')") public Object crearPuesto(@RequestBody PuestoRequest r) { return ResponseEntity.status(HttpStatus.CREATED).body(service.guardarPuesto(null, r)); }
    @PutMapping("/puestos/{id}") @PreAuthorize("hasAuthority('RH_ORGANIZACION_ADMIN')") public Object editarPuesto(@PathVariable Integer id, @RequestBody PuestoRequest r) { return service.guardarPuesto(id, r); }
    @DeleteMapping("/puestos/{id}") @PreAuthorize("hasAuthority('RH_ORGANIZACION_ADMIN')") public ResponseEntity<Void> eliminarPuesto(@PathVariable Integer id) { service.eliminarPuesto(id); return ResponseEntity.noContent().build(); }
    @PutMapping("/puestos/{id}/reactivar") @PreAuthorize("hasAuthority('RH_ORGANIZACION_ADMIN')") public ResponseEntity<Void> reactivarPuesto(@PathVariable Integer id) { service.reactivarPuesto(id); return ResponseEntity.noContent().build(); }

    @GetMapping("/organizacion") @PreAuthorize("hasAuthority('RH_ORGANIZACION_VER')") public Object organizacion() { return service.listarOrganizacion(); }
    @PostMapping("/organizacion") @PreAuthorize("hasAuthority('RH_ORGANIZACION_ADMIN')") public Object asignarOrganizacion(@RequestBody OrganizacionPersonaRequest r) { return service.asignarOrganizacion(r); }
    @DeleteMapping("/organizacion/{personaId}") @PreAuthorize("hasAuthority('RH_ORGANIZACION_ADMIN')") public ResponseEntity<Void> eliminarOrganizacion(@PathVariable Integer personaId) { service.eliminarOrganizacion(personaId); return ResponseEntity.noContent().build(); }

    @GetMapping("/flujos") @PreAuthorize("hasAuthority('RH_FLUJOS_VER')") public Object flujos() { return service.listarFlujos(); }
    @PostMapping("/flujos") @PreAuthorize("hasAuthority('RH_FLUJOS_ADMIN')") public Object crearFlujo(@RequestBody FlujoAprobacionRequest r) { return ResponseEntity.status(HttpStatus.CREATED).body(service.guardarFlujo(null, r)); }
    @PutMapping("/flujos/{id}") @PreAuthorize("hasAuthority('RH_FLUJOS_ADMIN')") public Object editarFlujo(@PathVariable Integer id, @RequestBody FlujoAprobacionRequest r) { return service.guardarFlujo(id, r); }
    @DeleteMapping("/flujos/{id}") @PreAuthorize("hasAuthority('RH_FLUJOS_ADMIN')") public ResponseEntity<Void> eliminarFlujo(@PathVariable Integer id) { service.eliminarFlujo(id); return ResponseEntity.noContent().build(); }
    @PutMapping("/flujos/{id}/reactivar") @PreAuthorize("hasAuthority('RH_FLUJOS_ADMIN')") public ResponseEntity<Void> reactivarFlujo(@PathVariable Integer id) { service.reactivarFlujo(id); return ResponseEntity.noContent().build(); }

    @GetMapping("/solicitudes") @PreAuthorize("hasAuthority('RH_SOLICITUDES_VER')") public Object solicitudes(Authentication a, @RequestParam(defaultValue = "false") boolean todas) { return service.listarSolicitudes(a.getName(), todas && tiene(a, "RH_SOLICITUDES_ADMIN")); }
    @PostMapping("/solicitudes") @PreAuthorize("hasAuthority('RH_SOLICITUDES_CREAR')") public Object crearSolicitud(Authentication a, @RequestBody SolicitudRhRequest r) { return ResponseEntity.status(HttpStatus.CREATED).body(service.crearSolicitud(a.getName(), r)); }
    @PostMapping("/solicitudes/{id}/aprobar") @PreAuthorize("hasAuthority('RH_SOLICITUDES_APROBAR')") public Object aprobar(Authentication a, @PathVariable Integer id, @RequestBody(required = false) AprobacionRequest r) { return service.responderSolicitud(a.getName(), id, true, r == null ? null : r.comentario()); }
    @PostMapping("/solicitudes/{id}/rechazar") @PreAuthorize("hasAuthority('RH_SOLICITUDES_APROBAR')") public Object rechazar(Authentication a, @PathVariable Integer id, @RequestBody(required = false) AprobacionRequest r) { return service.responderSolicitud(a.getName(), id, false, r == null ? null : r.comentario()); }
    @PostMapping("/solicitudes/{id}/cancelar") @PreAuthorize("hasAuthority('RH_SOLICITUDES_CREAR')") public Object cancelar(Authentication a, @PathVariable Integer id) { return service.cancelarSolicitud(a.getName(), id); }

    @GetMapping("/horas-extras") @PreAuthorize("hasAuthority('RH_HORAS_EXTRAS_VER')") public Object horasExtras(Authentication a, @RequestParam(defaultValue = "false") boolean todas) { return service.listarHorasExtras(a.getName(), todas && (tiene(a, "RH_HORAS_EXTRAS_ADMIN") || tiene(a, "RH_HORAS_EXTRAS_APROBAR"))); }
    @GetMapping("/horas-extras/saldo") @PreAuthorize("hasAuthority('RH_HORAS_EXTRAS_VER')") public Object saldoHorasExtras(Authentication a) { return service.saldoHorasExtras(a.getName()); }
    @PostMapping("/horas-extras") @PreAuthorize("hasAuthority('RH_HORAS_EXTRAS_CREAR')") public Object crearHoraExtra(Authentication a, @RequestBody HoraExtraRequest r) { return ResponseEntity.status(HttpStatus.CREATED).body(service.crearHoraExtra(a.getName(), r)); }
    @PutMapping("/horas-extras/{id}") @PreAuthorize("hasAuthority('RH_HORAS_EXTRAS_CREAR')") public Object editarHoraExtra(Authentication a, @PathVariable Integer id, @RequestBody HoraExtraRequest r) { return service.actualizarHoraExtra(a.getName(), id, r); }
    @DeleteMapping("/horas-extras/{id}") @PreAuthorize("hasAuthority('RH_HORAS_EXTRAS_CREAR')") public ResponseEntity<Void> eliminarHoraExtra(Authentication a, @PathVariable Integer id) { service.eliminarHoraExtra(a.getName(), id); return ResponseEntity.noContent().build(); }
    @PostMapping("/horas-extras/{id}/aprobar") @PreAuthorize("hasAuthority('RH_HORAS_EXTRAS_APROBAR')") public Object aprobarHoraExtra(Authentication a, @PathVariable Integer id) { return service.responderHoraExtra(a.getName(), id, true); }
    @PostMapping("/horas-extras/{id}/rechazar") @PreAuthorize("hasAuthority('RH_HORAS_EXTRAS_APROBAR')") public Object rechazarHoraExtra(Authentication a, @PathVariable Integer id) { return service.responderHoraExtra(a.getName(), id, false); }

    private boolean tiene(Authentication authentication, String authority) {
        return authentication.getAuthorities().stream().anyMatch(a -> authority.equals(a.getAuthority()));
    }
}
