package com.bcsystems.siga.dto;
import java.time.LocalDate;
public record SolicitudRhRequest(String tipo, String titulo, String descripcion, LocalDate fechaInicio, LocalDate fechaFin, Integer minutos, String datosJson, Integer flujoId) {}
