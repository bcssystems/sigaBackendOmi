package com.bcsystems.siga.dto;
import java.time.LocalDate;
public record OrganizacionPersonaRequest(Integer personaId, Integer areaId, Integer puestoId, LocalDate fechaIngreso, Boolean activo) {}
