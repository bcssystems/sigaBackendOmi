package com.bcsystems.siga.dto;
import com.bcsystems.siga.domain.en.EstadoHoraExtra;
import com.bcsystems.siga.domain.en.TipoCompensacionHoraExtra;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
public record HoraExtraResponse(Integer id, Integer personaId, String persona, LocalDate fecha, Integer minutos, Integer minutosUtilizados, String motivo, TipoCompensacionHoraExtra compensacion, BigDecimal monto, EstadoHoraExtra estado, String aprobador, LocalDate fechaCompensacion, LocalDateTime creadoEn, Boolean automatica) {}
