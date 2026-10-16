package mx.nutrisaas.calculos.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Reparto de las kcal objetivo entre proteínas, lípidos e hidratos. Los hidratos son lo que resta, así que no se
 * piden ni se guardan. Valida las reglas duras de la base; el AMDR solo genera avisos.
 *
 * @param kcal kcal objetivo del día (600–6000)
 * @param proteinaPct % de las kcal en proteínas (&gt; 0)
 * @param lipidosPct % de las kcal en lípidos (&gt; 0); proteínas + lípidos &lt; 100
 */
public record DistribucionMacros(BigDecimal kcal, BigDecimal proteinaPct, BigDecimal lipidosPct) {

    public static final BigDecimal KCAL_MINIMAS = new BigDecimal("600");
    public static final BigDecimal KCAL_MAXIMAS = new BigDecimal("6000");
    private static final BigDecimal CIEN = BigDecimal.valueOf(100);
    private static final int ESCALA_INTERNA = 6;

    public DistribucionMacros {
        if (kcal.compareTo(KCAL_MINIMAS) < 0 || kcal.compareTo(KCAL_MAXIMAS) > 0) {
            throw new CalculoInvalidoException("Las kcal objetivo deben estar entre 600 y 6000.");
        }
        if (proteinaPct.signum() <= 0 || lipidosPct.signum() <= 0) {
            throw new CalculoInvalidoException("Los porcentajes de proteínas y lípidos deben ser mayores a 0.");
        }
        if (proteinaPct.add(lipidosPct).compareTo(CIEN) >= 0) {
            throw new CalculoInvalidoException("Proteínas y lípidos deben sumar menos de 100 %.");
        }
    }

    public BigDecimal hidratosPct() {
        return CIEN.subtract(proteinaPct).subtract(lipidosPct);
    }

    public BigDecimal porcentaje(Macronutriente macro) {
        return switch (macro) {
            case PROTEINA -> proteinaPct;
            case LIPIDOS -> lipidosPct;
            case HIDRATOS -> hidratosPct();
        };
    }

    /** kcal que aporta el macronutriente (sin redondear). */
    public BigDecimal kcalDe(Macronutriente macro) {
        return kcal.multiply(porcentaje(macro)).divide(CIEN, ESCALA_INTERNA, RoundingMode.HALF_UP);
    }

    /** Gramos del macronutriente (sin redondear). */
    public BigDecimal gramosDe(Macronutriente macro) {
        return kcalDe(macro).divide(macro.kcalPorGramo(), ESCALA_INTERNA, RoundingMode.HALF_UP);
    }

    /** Macronutrientes que quedan fuera del rango de referencia. No es un error. */
    public List<AvisoRango> avisos() {
        List<AvisoRango> avisos = new ArrayList<>();
        for (Macronutriente macro : Macronutriente.values()) {
            BigDecimal pct = porcentaje(macro);
            if (pct.compareTo(macro.minimoPct()) < 0) {
                avisos.add(new AvisoRango(macro, pct, true));
            } else if (pct.compareTo(macro.maximoPct()) > 0) {
                avisos.add(new AvisoRango(macro, pct, false));
            }
        }
        return avisos;
    }
}
