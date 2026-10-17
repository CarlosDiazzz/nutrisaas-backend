package mx.nutrisaas.calculos.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Totales y adecuación de una distribución de equivalentes. Todo es derivado: nada de esto se guarda.
 *
 * <p>Adecuación = real ÷ objetivo × 100; es adecuada entre 90 y 110 %. Las metas de gramos se calculan sin
 * redondear (la de lípidos de 1,600 kcal con 30 % es 53.33 g, no 53.3).
 */
public final class CalculadoraDistribucion {

    public static final BigDecimal ADECUACION_MINIMA_PCT = new BigDecimal("90");
    public static final BigDecimal ADECUACION_MAXIMA_PCT = new BigDecimal("110");
    private static final BigDecimal CIEN = BigDecimal.valueOf(100);
    private static final int ESCALA_INTERNA = 6;

    private CalculadoraDistribucion() {}

    /**
     * Una celda de la cuadrícula.
     *
     * @param tiempoComida código del tiempo de comida
     * @param subgrupoId subgrupo del SMAE
     * @param equivalentes número de equivalentes (&gt; 0)
     */
    public record Celda(String tiempoComida, Short subgrupoId, BigDecimal equivalentes) {}

    /** Real contra objetivo de un nutriente. */
    public record Adecuacion(BigDecimal real, BigDecimal objetivo, BigDecimal porcentaje, boolean esAdecuada) {}

    public record Resultado(
            Map<Short, BigDecimal> equivalentesPorSubgrupo,
            Map<Short, BigDecimal> kcalPorSubgrupo,
            Map<String, BigDecimal> kcalPorTiempo,
            AporteNutricional total,
            Adecuacion energia,
            Adecuacion proteina,
            Adecuacion lipidos,
            Adecuacion hidratos) {}

    /**
     * @param aportePorSubgrupo aporte promedio de un equivalente de cada subgrupo (SMAE)
     * @param objetivo kcal y reparto de macronutrientes del plan
     */
    public static Resultado calcular(
            List<Celda> celdas, Map<Short, AporteNutricional> aportePorSubgrupo, DistribucionMacros objetivo) {
        Map<Short, BigDecimal> equivalentes = new LinkedHashMap<>();
        Map<Short, BigDecimal> kcalSubgrupo = new LinkedHashMap<>();
        Map<String, BigDecimal> kcalTiempo = new LinkedHashMap<>();
        BigDecimal energia = BigDecimal.ZERO;
        BigDecimal proteina = BigDecimal.ZERO;
        BigDecimal lipidos = BigDecimal.ZERO;
        BigDecimal hidratos = BigDecimal.ZERO;
        for (Celda celda : celdas) {
            AporteNutricional aporte = aportePorSubgrupo.get(celda.subgrupoId());
            if (aporte == null) {
                throw new CalculoInvalidoException("Subgrupo desconocido: " + celda.subgrupoId());
            }
            BigDecimal kcal = aporte.energiaKcal().multiply(celda.equivalentes());
            equivalentes.merge(celda.subgrupoId(), celda.equivalentes(), BigDecimal::add);
            kcalSubgrupo.merge(celda.subgrupoId(), kcal, BigDecimal::add);
            kcalTiempo.merge(celda.tiempoComida(), kcal, BigDecimal::add);
            energia = energia.add(kcal);
            proteina = proteina.add(aporte.proteinaG().multiply(celda.equivalentes()));
            lipidos = lipidos.add(aporte.lipidosG().multiply(celda.equivalentes()));
            hidratos = hidratos.add(aporte.hidratosG().multiply(celda.equivalentes()));
        }
        return new Resultado(
                equivalentes,
                kcalSubgrupo,
                kcalTiempo,
                new AporteNutricional(energia, proteina, lipidos, hidratos),
                adecuacion(energia, objetivo.kcal()),
                adecuacion(proteina, objetivo.gramosDe(Macronutriente.PROTEINA)),
                adecuacion(lipidos, objetivo.gramosDe(Macronutriente.LIPIDOS)),
                adecuacion(hidratos, objetivo.gramosDe(Macronutriente.HIDRATOS)));
    }

    private static Adecuacion adecuacion(BigDecimal real, BigDecimal objetivo) {
        BigDecimal porcentaje = real.multiply(CIEN).divide(objetivo, ESCALA_INTERNA, RoundingMode.HALF_UP);
        boolean esAdecuada = porcentaje.compareTo(ADECUACION_MINIMA_PCT) >= 0
                && porcentaje.compareTo(ADECUACION_MAXIMA_PCT) <= 0;
        return new Adecuacion(real, objetivo, porcentaje, esAdecuada);
    }
}
