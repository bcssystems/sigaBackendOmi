package com.bcsystems.siga.domain.en;

import java.util.Arrays;
import java.util.List;

public enum TipoDocumentoPersona {
    INE("INE", false),
    CURP("CURP", false),
    COMPROBANTE_DOMICILIO("Comprobante de domicilio", false),
    COPIA_CONTRATO("Copia de contrato", false),
    ACTA_NACIMIENTO("Acta de nacimiento", false),
    RFC("RFC", false),
    NSS("NSS", false),
    FOTO("Foto", false),
    COMPROBANTE_ESTUDIO("Comprobante de estudio", false),
    DATOS_BANCO("Datos de banco", false),
    ACTA_MATRIMONIO("Acta de matrimonio", true),
    CURP_DEPENDIENTE("CURP de dependiente", true),
    REGLAMENTO_INTERNO("Reglamento interno", false),
    SOLICITUD_EMPLEO("Solicitud de empleo", false),
    CURRICULUM("Curriculum", false),
    CARTAS_RECOMENDACION("Cartas de recomendación", false),
    CONSTANCIAS_CURSOS_CERTIFICADOS("Constancias de cursos o certificados", false);

    private final String etiqueta;
    private final boolean opcional;

    TipoDocumentoPersona(String etiqueta, boolean opcional) {
        this.etiqueta = etiqueta;
        this.opcional = opcional;
    }

    public String getEtiqueta() { return etiqueta; }
    public boolean isOpcional() { return opcional; }

    public static List<TipoDocumentoPersona> valores() { return Arrays.asList(values()); }
}
