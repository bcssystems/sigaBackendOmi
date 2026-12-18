package com.bcsystems.siga.dto;

import java.time.LocalDateTime;
import java.util.List;

public record CorreoMensajeResponse(
        long uid,
        String carpeta,
        String remitente,
        String remitenteNombre,
        String para,
        String cc,
        String asunto,
        LocalDateTime fecha,
        boolean leido,
        String cuerpo,
        List<CorreoAdjuntoResponse> adjuntos
) {}
