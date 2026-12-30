package com.bcsystems.siga.dto;
import com.bcsystems.siga.domain.en.EstadoSolicitudRh;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
public record SolicitudRhResponse(Integer id, Integer solicitanteId, String solicitante, String tipo, String titulo, String descripcion, LocalDate fechaInicio, LocalDate fechaFin, Integer minutos, BigDecimal montoEstimado, EstadoSolicitudRh estado, String flujo, LocalDateTime creadoEn, List<SolicitudAprobacionResponse> aprobaciones) {}
