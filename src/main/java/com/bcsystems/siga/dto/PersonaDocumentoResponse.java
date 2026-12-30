package com.bcsystems.siga.dto;

import java.time.LocalDateTime;

public record PersonaDocumentoResponse(
        Integer id,
        Integer personaId,
        String tipo,
        String etiqueta,
        boolean opcional,
        String nombreArchivo,
        String tipoContenido,
        long tamano,
        LocalDateTime fechaActualizacion,
        String actualizadoPor,
        String descargaUrl,
        Integer documentoCompendioId,
        String documentoCompendioTitulo,
        boolean firmaRequerida,
        String firmaEstado
) {}
