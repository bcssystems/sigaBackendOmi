package com.bcsystems.siga.dto;

import java.util.List;

public record CorreoPaginaResponse(
        List<CorreoMensajeResumen> contenido,
        int pagina,
        int tamano,
        boolean hayMas
) {}
