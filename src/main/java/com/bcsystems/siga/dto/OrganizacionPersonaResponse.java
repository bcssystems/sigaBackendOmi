package com.bcsystems.siga.dto;
import java.time.LocalDate;
public record OrganizacionPersonaResponse(Integer id, Integer personaId, String personaNombre, String usuario, Integer areaId, String areaNombre, Integer puestoId, String puestoNombre, LocalDate fechaIngreso, Boolean activo) {}
