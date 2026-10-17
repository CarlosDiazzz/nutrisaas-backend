package mx.nutrisaas.calculos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import mx.nutrisaas.calculos.dominio.AporteNutricional;
import mx.nutrisaas.calculos.dominio.CalculadoraDistribucion;
import mx.nutrisaas.calculos.dominio.CalculadoraDistribucion.Celda;
import mx.nutrisaas.calculos.dominio.CalculadoraDistribucion.Resultado;
import mx.nutrisaas.calculos.dominio.CalculoInvalidoException;
import mx.nutrisaas.calculos.dominio.DistribucionMacros;
import org.junit.jupiter.api.Test;

/** La distribución de la pantalla plan_distribucion: plan de Ana de 1,600 kcal con P 20 % y L 30 %. */
class CalculadoraDistribucionTest {

    private static final short VERDURAS = 1;
    private static final short FRUTAS = 2;
    private static final short CEREALES = 3;
    private static final short LEGUMINOSAS = 5;
    private static final short AOA_MUY_BAJO = 6;
    private static final short AOA_MODERADO = 8;
    private static final short LECHE_DESCREMADA = 10;
    private static final short ACEITES_SIN = 14;
    private static final short ACEITES_CON = 15;

    private static final Map<Short, AporteNutricional> SMAE = Map.of(
            VERDURAS, aporte("25", "2", "0", "4"),
            FRUTAS, aporte("60", "0", "0", "15"),
            CEREALES, aporte("70", "2", "0", "15"),
            LEGUMINOSAS, aporte("120", "8", "1", "20"),
            AOA_MUY_BAJO, aporte("40", "7", "1", "0"),
            AOA_MODERADO, aporte("75", "7", "5", "0"),
            LECHE_DESCREMADA, aporte("95", "9", "2", "12"),
            ACEITES_SIN, aporte("45", "0", "5", "0"),
            ACEITES_CON, aporte("70", "3", "5", "3"));

    private static final DistribucionMacros PLAN_DE_ANA =
            new DistribucionMacros(new BigDecimal("1600"), new BigDecimal("20"), new BigDecimal("30"));

    private static AporteNutricional aporte(String kcal, String p, String l, String hc) {
        return new AporteNutricional(new BigDecimal(kcal), new BigDecimal(p), new BigDecimal(l), new BigDecimal(hc));
    }

    private static List<Celda> distribucionDeAna() {
        List<Celda> celdas = new ArrayList<>();
        // subgrupo, desayuno, col. matutina, comida, col. vespertina, cena
        double[][] cuadricula = {
            {VERDURAS, 1, 0, 2, 0, 1},
            {FRUTAS, 1, 1, 0, 0, 0},
            {CEREALES, 2, 0, 3, 0, 2},
            {LEGUMINOSAS, 0, 0, 1, 0, 0},
            {AOA_MUY_BAJO, 0, 0, 2, 0, 1},
            {AOA_MODERADO, 1, 0, 0, 0, 1},
            {LECHE_DESCREMADA, 1, 0, 0, 0.5, 0},
            {ACEITES_SIN, 1, 0, 2, 0, 2},
            {ACEITES_CON, 0, 1, 0, 1, 0}
        };
        String[] tiempos = {"DESAYUNO", "COLACION_MATUTINA", "COMIDA", "COLACION_VESPERTINA", "CENA"};
        for (double[] fila : cuadricula) {
            for (int i = 0; i < tiempos.length; i++) {
                if (fila[i + 1] > 0) {
                    celdas.add(new Celda(tiempos[i], (short) fila[0], BigDecimal.valueOf(fila[i + 1])));
                }
            }
        }
        return celdas;
    }

    private static BigDecimal a1(BigDecimal valor) {
        return valor.setScale(1, RoundingMode.HALF_UP);
    }

    @Test
    void deberiaCalcularLosTotalesYLaAdecuacionDeAna() {
        Resultado resultado = CalculadoraDistribucion.calcular(distribucionDeAna(), SMAE, PLAN_DE_ANA);

        assertThat(resultado.total().energiaKcal()).isEqualByComparingTo("1607.5");
        assertThat(resultado.total().proteinaG()).isEqualByComparingTo("84.5");
        assertThat(resultado.total().lipidosG()).isEqualByComparingTo("52");
        assertThat(resultado.total().hidratosG()).isEqualByComparingTo("195");
        assertThat(a1(resultado.energia().porcentaje())).isEqualByComparingTo("100.5");
        assertThat(a1(resultado.proteina().porcentaje())).isEqualByComparingTo("105.6");
        assertThat(a1(resultado.lipidos().porcentaje())).isEqualByComparingTo("97.5");
        assertThat(a1(resultado.hidratos().porcentaje())).isEqualByComparingTo("97.5");
        assertThat(resultado.energia().esAdecuada()).isTrue();
        assertThat(resultado.proteina().esAdecuada()).isTrue();
        assertThat(a1(resultado.lipidos().objetivo())).isEqualByComparingTo("53.3");
    }

    @Test
    void deberiaCalcularLaEnergiaPorTiempoYPorSubgrupo() {
        Resultado resultado = CalculadoraDistribucion.calcular(distribucionDeAna(), SMAE, PLAN_DE_ANA);

        assertThat(resultado.kcalPorTiempo().get("DESAYUNO")).isEqualByComparingTo("440");
        assertThat(resultado.kcalPorTiempo().get("COLACION_MATUTINA")).isEqualByComparingTo("130");
        assertThat(resultado.kcalPorTiempo().get("COMIDA")).isEqualByComparingTo("550");
        assertThat(resultado.kcalPorTiempo().get("COLACION_VESPERTINA")).isEqualByComparingTo("117.5");
        assertThat(resultado.kcalPorTiempo().get("CENA")).isEqualByComparingTo("370");
        assertThat(resultado.equivalentesPorSubgrupo().get(LECHE_DESCREMADA)).isEqualByComparingTo("1.5");
        assertThat(resultado.kcalPorSubgrupo().get(LECHE_DESCREMADA)).isEqualByComparingTo("142.5");
        assertThat(resultado.kcalPorSubgrupo().get(CEREALES)).isEqualByComparingTo("490");
        assertThat(resultado.kcalPorSubgrupo().get(ACEITES_SIN)).isEqualByComparingTo("225");
    }

    @Test
    void laAdecuacionDeberiaSerVerdeSoloEntre90Y110PorCiento() {
        // 90 % y 110 % exactos son adecuados; fuera, no.
        DistribucionMacros mil = new DistribucionMacros(new BigDecimal("1000"), new BigDecimal("20"), new BigDecimal("30"));
        Map<Short, AporteNutricional> mapa = Map.of(FRUTAS, aporte("100", "0", "0", "0"));

        assertThat(CalculadoraDistribucion.calcular(List.of(new Celda("DESAYUNO", FRUTAS, new BigDecimal("9"))), mapa, mil)
                        .energia().esAdecuada()).isTrue();
        assertThat(CalculadoraDistribucion.calcular(List.of(new Celda("DESAYUNO", FRUTAS, new BigDecimal("11"))), mapa, mil)
                        .energia().esAdecuada()).isTrue();
        assertThat(CalculadoraDistribucion.calcular(List.of(new Celda("DESAYUNO", FRUTAS, new BigDecimal("8.5"))), mapa, mil)
                        .energia().esAdecuada()).isFalse();
        assertThat(CalculadoraDistribucion.calcular(List.of(new Celda("DESAYUNO", FRUTAS, new BigDecimal("11.5"))), mapa, mil)
                        .energia().esAdecuada()).isFalse();
    }

    @Test
    void unaDistribucionVaciaDeberiaDar0PorCiento() {
        Resultado resultado = CalculadoraDistribucion.calcular(List.of(), SMAE, PLAN_DE_ANA);

        assertThat(resultado.total().energiaKcal()).isEqualByComparingTo("0");
        assertThat(resultado.energia().porcentaje()).isEqualByComparingTo("0");
        assertThat(resultado.energia().esAdecuada()).isFalse();
        assertThat(resultado.kcalPorTiempo()).isEmpty();
    }

    @Test
    void unSubgrupoDesconocidoDeberiaLanzarLaExcepcion() {
        assertThatThrownBy(() -> CalculadoraDistribucion.calcular(
                        List.of(new Celda("DESAYUNO", (short) 99, BigDecimal.ONE)), SMAE, PLAN_DE_ANA))
                .isInstanceOf(CalculoInvalidoException.class);
    }
}
