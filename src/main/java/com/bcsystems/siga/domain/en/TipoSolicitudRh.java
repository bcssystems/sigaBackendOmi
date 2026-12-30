package com.bcsystems.siga.domain.en;

import com.bcsystems.siga.exception.InvalidEntryException;

import java.util.Arrays;

public enum TipoSolicitudRh {
    GENERAL("Solicitud general"),
    VACACIONES("Vacaciones"),
    PERMISO_AUSENCIA("Permiso de ausencia"),
    PERMISO_HORAS("Permiso por horas"),
    MATERNIDAD("Maternidad"),
    PATERNIDAD("Paternidad"),
    INCAPACIDAD("Incapacidad"),
    OTRO("Otro"),
    REMUNERACION_HORAS_EXTRA("Remuneración de horas extra"),
    COMPENSACION_HORAS_EXTRA("Tiempo compensatorio de horas extra");

    private final String nombre;

    TipoSolicitudRh(String nombre) {
        this.nombre = nombre;
    }

    public String getNombre() {
        return nombre;
    }

    public static TipoSolicitudRh desde(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidEntryException("El tipo de solicitud es obligatorio");
        }
        return Arrays.stream(values())
                .filter(tipo -> tipo.name().equalsIgnoreCase(value.trim()))
                .findFirst()
                .orElseThrow(() -> new InvalidEntryException("El tipo de solicitud no está definido"));
    }
}
