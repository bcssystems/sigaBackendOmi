package com.bcsystems.siga.dto;

public record CompendioActualizarRequest(String titulo, String categoria, String descripcion,
                                         Boolean publicado, Boolean requiereLectura, Boolean requiereFirma,
                                         String tipoDocumentoRelacionado) {}
