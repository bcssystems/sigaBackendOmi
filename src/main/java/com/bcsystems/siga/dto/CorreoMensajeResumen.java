package com.bcsystems.siga.dto;

import java.time.LocalDateTime;

public record CorreoMensajeResumen(
        long uid,
        String carpeta,
        String remitente,
        String remitenteNombre,
        String para,
        String asunto,
        LocalDateTime fecha,
        boolean leido,
        boolean tieneAdjuntos,
        String vistaPrevia
) {}
