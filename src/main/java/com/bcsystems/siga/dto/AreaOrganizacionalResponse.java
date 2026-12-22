package com.bcsystems.siga.dto;
public record AreaOrganizacionalResponse(Integer id, String nombre, String codigo, String descripcion, Integer areaPadreId, String areaPadreNombre, Integer responsableId, String responsableNombre, Boolean activo) {}
