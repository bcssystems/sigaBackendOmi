package com.bcsystems.siga.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ComisionResponse(
        Long id,
        Integer personaId,
        String personaNombre,
        String concepto,
        String tipo,
        BigDecimal monto,
        LocalDate fecha,
        String estado
) {}
