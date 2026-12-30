package com.bcsystems.siga.dto;
import java.time.LocalDateTime;
public record CompendioDocumentoResponse(Integer id, String titulo, String categoria, String descripcion, String nombreArchivo, String tipoContenido, Long tamano, Integer version, Boolean vigente, Boolean requiereLectura, Boolean requiereFirma, String subidoPor, LocalDateTime fechaPublicacion, String descargaUrl, String estadoFirma, String tipoDocumentoRelacionado) {}
