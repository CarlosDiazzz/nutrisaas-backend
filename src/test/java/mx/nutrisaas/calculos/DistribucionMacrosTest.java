package mx.nutrisaas.calculos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import mx.nutrisaas.calculos.dominio.AvisoRango;
import mx.nutrisaas.calculos.dominio.CalculoInvalidoException;
import mx.nutrisaas.calculos.dominio.DistribucionMacros;
import mx.nutrisaas.calculos.dominio.Macronutriente;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DistribucionMacrosTest {

    private static DistribucionMacros macros(String kcal, String proteina, String lipidos) {
        return new DistribucionMacros(new BigDecimal(kcal), new BigDecimal(proteina), new BigDecimal(lipidos));
    }

    private static BigDecimal a1(BigDecimal valor) {
        return valor.setScale(1, RoundingMode.HALF_UP);
    }

    @Test
    void deberiaRepartirElPlanDeAnaDe1600KcalConP20YL30() {
        DistribucionMacros plan = macros("1600", "20", "30");

        assertThat(plan.hidratosPct()).isEqualByComparingTo("50");
        assertThat(a1(plan.gramosDe(Macronutriente.PROTEINA))).isEqualByComparingTo("80.0");
        assertThat(a1(plan.gramosDe(Macronutriente.LIPIDOS))).isEqualByComparingTo("53.3");
        assertThat(a1(plan.gramosDe(Macronutriente.HIDRATOS))).isEqualByComparingTo("200.0");
        assertThat(a1(plan.kcalDe(Macronutriente.PROTEINA))).isEqualByComparingTo("320.0");
        assertThat(a1(plan.kcalDe(Macronutriente.LIPIDOS))).isEqualByComparingTo("480.0");
        assertThat(a1(plan.kcalDe(Macronutriente.HIDRATOS))).isEqualByComparingTo("800.0");
        assertThat(plan.avisos()).isEmpty();
    }

    @Test
    void laMetaDeLipidosDeberiaConservarLosDecimalesSinRedondear() {
        // 53.33 g sin redondear: con eso se calcula la adecuación de la pantalla (52 / 53.33 = 97.5 %).
        assertThat(macros("1600", "20", "30").gramosDe(Macronutriente.LIPIDOS)).isEqualByComparingTo("53.333333");
    }

    @ParameterizedTest(name = "P {0} % + L {1} % no es válido")
    @CsvSource({"60, 40", "70, 40", "50.0, 50.0"})
    void unaSumaDe100OMasDeberiaLanzarLaExcepcion(String proteina, String lipidos) {
        assertThatThrownBy(() -> macros("1600", proteina, lipidos))
                .isInstanceOf(CalculoInvalidoException.class)
                .hasMessageContaining("menos de 100");
    }

    @Test
    void deberiaAceptarUnaSumaJustoDebajoDe100() {
        assertThat(macros("1600", "50", "49.9").hidratosPct()).isEqualByComparingTo("0.1");
    }

    @ParameterizedTest(name = "{0} kcal no es válido")
    @CsvSource({"599.9", "6000.1", "0", "-100"})
    void lasKcalFueraDe600A6000DeberianLanzarLaExcepcion(String kcal) {
        assertThatThrownBy(() -> macros(kcal, "20", "30"))
                .isInstanceOf(CalculoInvalidoException.class)
                .hasMessageContaining("600 y 6000");
    }

    @ParameterizedTest
    @CsvSource({"600", "6000"})
    void deberiaAceptarLosLimitesDeKcal(String kcal) {
        assertThat(macros(kcal, "20", "30").kcal()).isEqualByComparingTo(kcal);
    }

    @ParameterizedTest(name = "P {0} %, L {1} %")
    @CsvSource({"0, 30", "20, 0", "-5, 30"})
    void losPorcentajesDeProteinaYLipidosDebenSerMayoresA0(String proteina, String lipidos) {
        assertThatThrownBy(() -> macros("1600", proteina, lipidos))
                .isInstanceOf(CalculoInvalidoException.class)
                .hasMessageContaining("mayores a 0");
    }

    @Test
    void unPorcentajeFueraDelAmdrDeberiaGenerarAvisoNoExcepcion() {
        // P 40 % (> 35), L 15 % (< 20), HC 45 % (en rango)
        DistribucionMacros plan = macros("1600", "40", "15");

        assertThat(plan.avisos())
                .extracting(AvisoRango::macronutriente, AvisoRango::porDebajo)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(Macronutriente.PROTEINA, false),
                        org.assertj.core.groups.Tuple.tuple(Macronutriente.LIPIDOS, true));
        assertThat(plan.avisos().get(0).mensaje()).contains("Proteínas").contains("por encima").contains("10–35");
        assertThat(plan.avisos().get(1).mensaje()).contains("Lípidos").contains("por debajo");
    }

    @Test
    void loshidratosFueraDeRangoTambienDeberianAvisar() {
        // P 10 %, L 20 % → HC 70 % (> 65)
        assertThat(macros("2000", "10", "20").avisos())
                .singleElement()
                .satisfies(aviso -> {
                    assertThat(aviso.macronutriente()).isEqualTo(Macronutriente.HIDRATOS);
                    assertThat(aviso.porDebajo()).isFalse();
                });
        // P 35 %, L 35 % → HC 30 % (< 45)
        assertThat(macros("2000", "35", "35").avisos())
                .singleElement()
                .satisfies(aviso -> assertThat(aviso.porDebajo()).isTrue());
    }

    @ParameterizedTest(name = "{0} {1} % está en rango")
    @CsvSource({"10, 20", "35, 35", "20, 30"})
    void losLimitesDelAmdrNoDeberianAvisar(String proteina, String lipidos) {
        // (10, 20 → HC 70 sí avisa; el caso se cubre arriba) aquí solo se revisan proteínas y lípidos
        DistribucionMacros plan = macros("2000", proteina, lipidos);

        assertThat(plan.avisos())
                .noneMatch(aviso -> aviso.macronutriente() != Macronutriente.HIDRATOS);
    }

    @Test
    void cadaMacronutrienteDeberiaExponerSuRangoYSusKcalPorGramo() {
        assertThat(Macronutriente.PROTEINA.kcalPorGramo()).isEqualByComparingTo("4");
        assertThat(Macronutriente.LIPIDOS.kcalPorGramo()).isEqualByComparingTo("9");
        assertThat(Macronutriente.HIDRATOS.kcalPorGramo()).isEqualByComparingTo("4");
        assertThat(Macronutriente.HIDRATOS.minimoPct()).isEqualByComparingTo("45");
        assertThat(Macronutriente.HIDRATOS.maximoPct()).isEqualByComparingTo("65");
    }
}
