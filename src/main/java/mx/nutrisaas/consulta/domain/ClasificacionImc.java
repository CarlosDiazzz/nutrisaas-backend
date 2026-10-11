package mx.nutrisaas.consulta.domain;

import java.math.BigDecimal;

/** Clasificación del IMC según la OMS para adultos. */
public enum ClasificacionImc {
    BAJO_PESO("Bajo peso"),
    NORMAL("Normal"),
    PREOBESIDAD("Preobesidad"),
    OBESIDAD_I("Obesidad I"),
    OBESIDAD_II("Obesidad II"),
    OBESIDAD_III("Obesidad III");

    private static final BigDecimal LIMITE_NORMAL = new BigDecimal("18.5");
    private static final BigDecimal LIMITE_PREOBESIDAD = new BigDecimal("25.0");
    private static final BigDecimal LIMITE_OBESIDAD_I = new BigDecimal("30.0");
    private static final BigDecimal LIMITE_OBESIDAD_II = new BigDecimal("35.0");
    private static final BigDecimal LIMITE_OBESIDAD_III = new BigDecimal("40.0");

    private final String etiqueta;

    ClasificacionImc(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }

    /** Clasifica un IMC ya redondeado a un decimal (el valor que ve el nutriólogo). */
    public static ClasificacionImc de(BigDecimal imc) {
        if (imc.compareTo(LIMITE_NORMAL) < 0) return BAJO_PESO;
        if (imc.compareTo(LIMITE_PREOBESIDAD) < 0) return NORMAL;
        if (imc.compareTo(LIMITE_OBESIDAD_I) < 0) return PREOBESIDAD;
        if (imc.compareTo(LIMITE_OBESIDAD_II) < 0) return OBESIDAD_I;
        if (imc.compareTo(LIMITE_OBESIDAD_III) < 0) return OBESIDAD_II;
        return OBESIDAD_III;
    }
}
