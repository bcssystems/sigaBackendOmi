package com.bcsystems.siga.dto;
import com.bcsystems.siga.domain.en.ModoAprobacion;
import com.bcsystems.siga.domain.en.TipoAprobador;
public record FlujoPasoResponse(Integer id, Integer orden, String nombre, TipoAprobador tipoAprobador, Integer referenciaId, ModoAprobacion modo, Integer aprobacionesRequeridas) {}
