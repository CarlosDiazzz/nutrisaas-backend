package mx.nutrisaas.calculos.dominio;

import java.math.BigDecimal;

/** Clasificación del IMC según la OMS para adultos. */
public enum ClasificacionImc {
    BAJO_PESO("Bajo peso", "info"),
    NORMAL("Normal", "ok"),
    PREOBESIDAD("Preobesidad", "aviso"),
    OBESIDAD_I("Obesidad I", "error"),
    OBESIDAD_II("Obesidad II", "error"),
    OBESIDAD_III("Obesidad III", "error");

    private static final BigDecimal LIMITE_NORMAL = new BigDecimal("18.5");
    private static final BigDecimal LIMITE_PREOBESIDAD = new BigDecimal("25.0");
    private static final BigDecimal LIMITE_OBESIDAD_I = new BigDecimal("30.0");
    private static final BigDecimal LIMITE_OBESIDAD_II = new BigDecimal("35.0");
    private static final BigDecimal LIMITE_OBESIDAD_III = new BigDecimal("40.0");

    private final String etiqueta;
    private final String variante;

    ClasificacionImc(String etiqueta, String variante) {
        this.etiqueta = etiqueta;
        this.variante = variante;
    }

    public String etiqueta() {
        return etiqueta;
    }

    /** Variante de la insignia del sistema de diseño: info, ok, aviso o error. */
    public String variante() {
        return variante;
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
