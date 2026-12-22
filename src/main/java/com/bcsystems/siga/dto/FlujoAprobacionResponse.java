package com.bcsystems.siga.dto;
import java.util.List;
public record FlujoAprobacionResponse(Integer id, String codigo, String nombre, String tipoSolicitud, String descripcion, Boolean activo, List<FlujoPasoResponse> pasos) {}
