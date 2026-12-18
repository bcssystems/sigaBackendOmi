package com.bcsystems.siga.dto;

public record CorreoCarpetaResponse(
        String nombre,
        String etiqueta,
        int mensajes,
        int noLeidos,
        boolean sistema
) {}
