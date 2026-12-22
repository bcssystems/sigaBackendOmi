package com.bcsystems.siga.dto;
public record AreaOrganizacionalRequest(String nombre, String codigo, String descripcion, Integer areaPadreId, Integer responsableId, Boolean activo) {}
