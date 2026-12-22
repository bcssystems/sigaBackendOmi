package com.bcsystems.siga.dto;
import com.bcsystems.siga.domain.en.EstadoFirmaDocumento;
import java.time.LocalDateTime;
public record FirmaDocumentoResponse(Integer id, Integer documentoId, EstadoFirmaDocumento estado, LocalDateTime solicitadoEn, LocalDateTime firmadoEn) {}
