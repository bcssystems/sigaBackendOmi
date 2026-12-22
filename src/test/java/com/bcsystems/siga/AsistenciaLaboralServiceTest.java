package com.bcsystems.siga;

import com.bcsystems.siga.service.AsistenciaLaboralService;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AsistenciaLaboralServiceTest {
    @Test
    void entradaAntesDelHorarioNoGeneraRetardo() {
        assertEquals(0, AsistenciaLaboralService.calcularMinutosRetardo(
                LocalTime.of(9, 0), LocalTime.of(8, 45), 10));
    }

    @Test
    void entradaDespuesDelHorarioRestaToleranciaSinValoresNegativos() {
        assertEquals(5, AsistenciaLaboralService.calcularMinutosRetardo(
                LocalTime.of(9, 0), LocalTime.of(9, 15), 10));
        assertEquals(0, AsistenciaLaboralService.calcularMinutosRetardo(
                LocalTime.of(9, 0), LocalTime.of(9, 5), 10));
    }

    @Test
    void salidaAntesDelHorarioCalculaSalidaTemprana() {
        assertEquals(20, AsistenciaLaboralService.calcularMinutosSalidaTemprana(
                LocalTime.of(18, 0), LocalTime.of(17, 30), 10));
        assertEquals(0, AsistenciaLaboralService.calcularMinutosSalidaTemprana(
                LocalTime.of(18, 0), LocalTime.of(18, 5), 10));
    }
}
