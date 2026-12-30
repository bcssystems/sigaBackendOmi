package com.bcsystems.siga.dto;

import java.math.BigDecimal;

public record HoraExtraSaldoResponse(Integer minutosAcumulados, Integer minutosSolicitados,
                                     Integer minutosDisponibles, BigDecimal montoEstimado) {}
