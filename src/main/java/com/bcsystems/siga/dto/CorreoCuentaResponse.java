package com.bcsystems.siga.dto;

import java.time.LocalDateTime;

public record CorreoCuentaResponse(
        String correo,
        boolean activa,
        LocalDateTime ultimaConexion,
        String ultimoError
) {}
