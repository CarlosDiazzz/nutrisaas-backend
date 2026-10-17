package mx.nutrisaas.calculos.dominio;

import java.math.BigDecimal;

/** Macronutriente con su rango de referencia (AMDR, adultos) y sus kcal por gramo. */
public enum Macronutriente {
    PROTEINA("Proteínas", "10", "35", 4),
    LIPIDOS("Lípidos", "20", "35", 9),
    HIDRATOS("Hidratos de carbono", "45", "65", 4);

    private final String etiqueta;
    private final BigDecimal minimoPct;
    private final BigDecimal maximoPct;
    private final BigDecimal kcalPorGramo;

    Macronutriente(String etiqueta, String minimoPct, String maximoPct, int kcalPorGramo) {
        this.etiqueta = etiqueta;
        this.minimoPct = new BigDecimal(minimoPct);
        this.maximoPct = new BigDecimal(maximoPct);
        this.kcalPorGramo = BigDecimal.valueOf(kcalPorGramo);
    }

    public String etiqueta() {
        return etiqueta;
    }

    public BigDecimal minimoPct() {
        return minimoPct;
    }

    public BigDecimal maximoPct() {
        return maximoPct;
    }

    public BigDecimal kcalPorGramo() {
        return kcalPorGramo;
    }
}
