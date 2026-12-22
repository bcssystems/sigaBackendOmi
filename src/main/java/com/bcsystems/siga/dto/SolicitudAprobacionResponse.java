package com.bcsystems.siga.dto;
import com.bcsystems.siga.domain.en.EstadoAprobacionRh;
import java.time.LocalDateTime;
public record SolicitudAprobacionResponse(Integer id, Integer orden, String paso, String aprobador, String aprobadorUsuario, EstadoAprobacionRh estado, String comentario, LocalDateTime respondidoEn) {}
