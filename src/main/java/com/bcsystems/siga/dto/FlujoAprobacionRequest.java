package com.bcsystems.siga.dto;
import java.util.List;
public record FlujoAprobacionRequest(String codigo, String nombre, String tipoSolicitud, String descripcion, Boolean activo, List<FlujoPasoRequest> pasos) {}
