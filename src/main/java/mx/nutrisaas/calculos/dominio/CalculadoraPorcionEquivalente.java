package mx.nutrisaas.calculos.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.Optional;

/**
 * Calcula la porción que equivale a UN equivalente del SMAE. Las bases de datos abiertas dan nutrientes por
 * 100 g; el SMAE trabaja con equivalentes: la porción que aporta lo mismo que el promedio del subgrupo.
 *
 * <pre>gramos de 1 equivalente = aporte del subgrupo en el nutriente de referencia ÷ (nutriente por 100 g ÷ 100)</pre>
 *
 * <p>Es dominio puro: sin Spring, sin base de datos. Usa {@link BigDecimal} y redondea solo al presentar.
 */
public final class CalculadoraPorcionEquivalente {

    /** Desviación máxima de energía respecto al promedio del subgrupo antes de avisar. */
    public static final BigDecimal DESVIACION_MAXIMA_PCT = new BigDecimal("25");

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);
    private static final BigDecimal KCAL_POR_G_PROTEINA = BigDecimal.valueOf(4);
    private static final BigDecimal KCAL_POR_G_LIPIDO = BigDecimal.valueOf(9);
    private static final BigDecimal KCAL_POR_G_HIDRATO = BigDecimal.valueOf(4);
    private static final int ESCALA_INTERNA = 6;
    private static final int ESCALA_PRESENTACION = 1;

    private static final Map<String, NutrienteReferencia> REFERENCIA_POR_GRUPO = Map.of(
            "Verduras", NutrienteReferencia.ENERGIA,
            "Frutas", NutrienteReferencia.HIDRATOS,
            "Cereales y tubérculos", NutrienteReferencia.HIDRATOS,
            "Azúcares", NutrienteReferencia.HIDRATOS,
            "Leguminosas", NutrienteReferencia.HIDRATOS,
            "Leche", NutrienteReferencia.HIDRATOS,
            "Alimentos de origen animal", NutrienteReferencia.PROTEINA,
            "Aceites y grasas", NutrienteReferencia.LIPIDOS);

    private CalculadoraPorcionEquivalente() {}

    /** Nutriente de referencia del grupo; vacío si el grupo no es uno de los 8 del SMAE. */
    public static Optional<NutrienteReferencia> nutrienteDeReferencia(String nombreDelGrupo) {
        return Optional.ofNullable(REFERENCIA_POR_GRUPO.get(nombreDelGrupo));
    }

    /**
     * Gramos de un equivalente, con un decimal. Vacío si el nutriente de referencia no viene en los datos
     * o es 0: en ese caso no se sugiere porción y el nutriólogo debe capturarla.
     */
    public static Optional<BigDecimal> gramosPorEquivalente(
            AporteNutricional aporteDelSubgrupo, AporteNutricional por100g, NutrienteReferencia referencia) {
        BigDecimal delSubgrupo = aporteDelSubgrupo.de(referencia);
        BigDecimal en100g = por100g.de(referencia);
        if (delSubgrupo == null || en100g == null || en100g.signum() <= 0) {
            return Optional.empty();
        }
        BigDecimal gramos = delSubgrupo.multiply(CIEN).divide(en100g, ESCALA_INTERNA, RoundingMode.HALF_UP);
        return Optional.of(gramos.setScale(ESCALA_PRESENTACION, RoundingMode.HALF_UP));
    }

    /**
     * Aporte real de una porción en gramos y su desviación de energía respecto al promedio del subgrupo.
     * Si la fuente no publica la energía, se calcula con los factores de Atwater (4/9/4).
     */
    public static ResultadoPorcion evaluar(AporteNutricional aporteDelSubgrupo, AporteNutricional por100g, BigDecimal gramos) {
        BigDecimal factor = gramos.divide(CIEN, ESCALA_INTERNA, RoundingMode.HALF_UP);
        BigDecimal energiaPor100g = energiaPor100g(por100g);
        AporteNutricional aporte = new AporteNutricional(
                escalar(energiaPor100g, factor),
                escalar(por100g.proteinaG(), factor),
                escalar(por100g.lipidosG(), factor),
                escalar(por100g.hidratosG(), factor));

        BigDecimal energiaDelSubgrupo = aporteDelSubgrupo.energiaKcal();
        if (aporte.energiaKcal() == null || energiaDelSubgrupo == null || energiaDelSubgrupo.signum() <= 0) {
            return new ResultadoPorcion(aporte, null, false);
        }
        BigDecimal desviacion = aporte.energiaKcal()
                .subtract(energiaDelSubgrupo)
                .multiply(CIEN)
                .divide(energiaDelSubgrupo, ESCALA_PRESENTACION, RoundingMode.HALF_UP);
        return new ResultadoPorcion(aporte, desviacion, desviacion.abs().compareTo(DESVIACION_MAXIMA_PCT) > 0);
    }

    /** Energía por 100 g: la publicada o, si falta, 4·P + 9·L + 4·HC con los macronutrientes disponibles. */
    public static BigDecimal energiaPor100g(AporteNutricional por100g) {
        if (por100g.energiaKcal() != null) {
            return por100g.energiaKcal();
        }
        if (por100g.proteinaG() == null && por100g.lipidosG() == null && por100g.hidratosG() == null) {
            return null;
        }
        return cero(por100g.proteinaG()).multiply(KCAL_POR_G_PROTEINA)
                .add(cero(por100g.lipidosG()).multiply(KCAL_POR_G_LIPIDO))
                .add(cero(por100g.hidratosG()).multiply(KCAL_POR_G_HIDRATO));
    }

    private static BigDecimal escalar(BigDecimal valor, BigDecimal factor) {
        return valor == null ? null : valor.multiply(factor).setScale(ESCALA_PRESENTACION, RoundingMode.HALF_UP);
    }

    private static BigDecimal cero(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }
}
