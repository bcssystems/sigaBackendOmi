package com.bcsystems.siga.dto;
import com.bcsystems.siga.domain.en.TipoCompensacionHoraExtra;
import java.math.BigDecimal;
import java.time.LocalDate;
public record HoraExtraRequest(Integer personaId, LocalDate fecha, Integer minutos, String motivo, TipoCompensacionHoraExtra compensacion, BigDecimal monto, LocalDate fechaCompensacion) {}
