package mx.nutrisaas.calculos;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import mx.nutrisaas.calculos.dominio.AporteNutricional;
import mx.nutrisaas.calculos.dominio.CalculadoraPorcionEquivalente;
import mx.nutrisaas.calculos.dominio.NutrienteReferencia;
import mx.nutrisaas.calculos.dominio.ResultadoPorcion;
import org.junit.jupiter.api.Test;

class CalculadoraPorcionEquivalenteTest {

    /** Frutas del SMAE: 60 kcal, 0 g P, 0 g L, 15 g HC por equivalente. */
    private static final AporteNutricional FRUTAS = aporte("60", "0", "0", "15");

    private static AporteNutricional aporte(String kcal, String p, String l, String hc) {
        return new AporteNutricional(
                kcal == null ? null : new BigDecimal(kcal), new BigDecimal(p), new BigDecimal(l), new BigDecimal(hc));
    }

    @Test
    void deberiaCalcular108Punto7GramosDeManzanaEnFrutas() {
        AporteNutricional manzana = aporte("52", "0.26", "0.17", "13.8");

        var gramos = CalculadoraPorcionEquivalente.gramosPorEquivalente(FRUTAS, manzana, NutrienteReferencia.HIDRATOS);

        assertThat(gramos).contains(new BigDecimal("108.7"));
    }

    @Test
    void noDeberiaSugerirPorcionCuandoElNutrienteDeReferenciaEsCero() {
        AporteNutricional sinHidratos = aporte("884", "0", "100", "0");

        assertThat(CalculadoraPorcionEquivalente.gramosPorEquivalente(FRUTAS, sinHidratos, NutrienteReferencia.HIDRATOS))
                .isEmpty();
    }

    @Test
    void noDeberiaSugerirPorcionCuandoElNutrienteNoVieneEnLosDatos() {
        AporteNutricional sinHidratos = new AporteNutricional(new BigDecimal("52"), null, null, null);

        assertThat(CalculadoraPorcionEquivalente.gramosPorEquivalente(FRUTAS, sinHidratos, NutrienteReferencia.HIDRATOS))
                .isEmpty();
    }

    @Test
    void deberiaUsarLaEnergiaComoReferenciaDeVerduras() {
        AporteNutricional verduras = aporte("25", "2", "0", "4");
        AporteNutricional jitomate = aporte("18", "0.88", "0.2", "3.9");

        var gramos = CalculadoraPorcionEquivalente.gramosPorEquivalente(verduras, jitomate, NutrienteReferencia.ENERGIA);

        assertThat(gramos).contains(new BigDecimal("138.9"));
    }

    @Test
    void deberiaAsignarElNutrienteDeReferenciaDeLosOchoGrupos() {
        assertThat(CalculadoraPorcionEquivalente.nutrienteDeReferencia("Verduras")).contains(NutrienteReferencia.ENERGIA);
        assertThat(CalculadoraPorcionEquivalente.nutrienteDeReferencia("Frutas")).contains(NutrienteReferencia.HIDRATOS);
        assertThat(CalculadoraPorcionEquivalente.nutrienteDeReferencia("Cereales y tubérculos")).contains(NutrienteReferencia.HIDRATOS);
        assertThat(CalculadoraPorcionEquivalente.nutrienteDeReferencia("Azúcares")).contains(NutrienteReferencia.HIDRATOS);
        assertThat(CalculadoraPorcionEquivalente.nutrienteDeReferencia("Leguminosas")).contains(NutrienteReferencia.HIDRATOS);
        assertThat(CalculadoraPorcionEquivalente.nutrienteDeReferencia("Leche")).contains(NutrienteReferencia.HIDRATOS);
        assertThat(CalculadoraPorcionEquivalente.nutrienteDeReferencia("Alimentos de origen animal")).contains(NutrienteReferencia.PROTEINA);
        assertThat(CalculadoraPorcionEquivalente.nutrienteDeReferencia("Aceites y grasas")).contains(NutrienteReferencia.LIPIDOS);
        assertThat(CalculadoraPorcionEquivalente.nutrienteDeReferencia("Otro")).isEmpty();
    }

    @Test
    void noDeberiaAvisarCuandoLaEnergiaEstaCercaDelPromedio() {
        ResultadoPorcion resultado = CalculadoraPorcionEquivalente.evaluar(
                FRUTAS, aporte("52", "0.26", "0.17", "13.8"), new BigDecimal("108.7"));

        assertThat(resultado.aporte().energiaKcal()).isEqualByComparingTo("56.5");
        assertThat(resultado.desviacionEnergiaPct()).isEqualByComparingTo("-5.8");
        assertThat(resultado.seAlejaDelPromedio()).isFalse();
    }

    @Test
    void deberiaAvisarCuandoLaEnergiaSeDesviaMasDe25PorCiento() {
        // Crema de avellanas clasificada como fruta: 539 kcal/100 g, 57.5 g HC → 26.1 g por equivalente.
        AporteNutricional crema = aporte("539", "6.3", "30.9", "57.5");

        var gramos = CalculadoraPorcionEquivalente.gramosPorEquivalente(FRUTAS, crema, NutrienteReferencia.HIDRATOS).orElseThrow();
        ResultadoPorcion resultado = CalculadoraPorcionEquivalente.evaluar(FRUTAS, crema, gramos);

        assertThat(resultado.seAlejaDelPromedio()).isTrue();
        assertThat(resultado.desviacionEnergiaPct()).isGreaterThan(new BigDecimal("100"));
    }

    @Test
    void noDeberiaAvisarEnElLimiteExactoDe25PorCientoPeroSiDespues() {
        AporteNutricional subgrupo = aporte("100", "0", "0", "20");

        assertThat(CalculadoraPorcionEquivalente.evaluar(subgrupo, aporte("125", "0", "0", "0"), new BigDecimal("100"))
                        .seAlejaDelPromedio())
                .isFalse();
        assertThat(CalculadoraPorcionEquivalente.evaluar(subgrupo, aporte("126", "0", "0", "0"), new BigDecimal("100"))
                        .seAlejaDelPromedio())
                .isTrue();
        assertThat(CalculadoraPorcionEquivalente.evaluar(subgrupo, aporte("74", "0", "0", "0"), new BigDecimal("100"))
                        .seAlejaDelPromedio())
                .isTrue();
    }

    @Test
    void deberiaCalcularLaEnergiaConAtwaterCuandoLaFuenteNoLaPublica() {
        AporteNutricional sinEnergia = aporte(null, "0.26", "0.17", "13.8");

        // 4·0.26 + 9·0.17 + 4·13.8 = 57.77 kcal por 100 g
        assertThat(CalculadoraPorcionEquivalente.energiaPor100g(sinEnergia)).isEqualByComparingTo("57.77");
        assertThat(CalculadoraPorcionEquivalente.evaluar(FRUTAS, sinEnergia, new BigDecimal("100")).aporte().energiaKcal())
                .isEqualByComparingTo("57.8");
    }

    @Test
    void noDeberiaInventarEnergiaSinNingunNutriente() {
        AporteNutricional vacio = new AporteNutricional(null, null, null, null);

        ResultadoPorcion resultado = CalculadoraPorcionEquivalente.evaluar(FRUTAS, vacio, new BigDecimal("100"));

        assertThat(resultado.aporte().energiaKcal()).isNull();
        assertThat(resultado.desviacionEnergiaPct()).isNull();
        assertThat(resultado.seAlejaDelPromedio()).isFalse();
    }

    @Test
    void deberiaLeerCadaNutrienteDelAporte() {
        AporteNutricional aporte = aporte("70", "2", "1", "15");

        assertThat(aporte.de(NutrienteReferencia.ENERGIA)).isEqualByComparingTo("70");
        assertThat(aporte.de(NutrienteReferencia.PROTEINA)).isEqualByComparingTo("2");
        assertThat(aporte.de(NutrienteReferencia.LIPIDOS)).isEqualByComparingTo("1");
        assertThat(aporte.de(NutrienteReferencia.HIDRATOS)).isEqualByComparingTo("15");
        assertThat(NutrienteReferencia.PROTEINA.etiqueta()).isEqualTo("proteínas");
    }

    @Test
    void noDeberiaSugerirSiElSubgrupoNoTieneElNutrienteDeReferencia() {
        AporteNutricional subgrupoSinDato = new AporteNutricional(null, null, null, null);

        assertThat(CalculadoraPorcionEquivalente.gramosPorEquivalente(
                        subgrupoSinDato, aporte("52", "0.26", "0.17", "13.8"), NutrienteReferencia.HIDRATOS))
                .isEmpty();
    }

    @Test
    void noDeberiaCalcularDesviacionSiElSubgrupoNoTieneEnergia() {
        AporteNutricional sinEnergia = aporte("0", "0", "0", "0");

        ResultadoPorcion resultado =
                CalculadoraPorcionEquivalente.evaluar(sinEnergia, aporte("52", "0.26", "0.17", "13.8"), new BigDecimal("100"));

        assertThat(resultado.aporte().energiaKcal()).isEqualByComparingTo("52");
        assertThat(resultado.desviacionEnergiaPct()).isNull();
        assertThat(resultado.seAlejaDelPromedio()).isFalse();
    }

    @Test
    void deberiaCompletarLaEnergiaAunqueSoloVengaUnMacronutriente() {
        AporteNutricional soloHidratos = new AporteNutricional(null, null, null, new BigDecimal("10"));

        // Los macronutrientes ausentes cuentan como 0 al aplicar 4/9/4.
        assertThat(CalculadoraPorcionEquivalente.energiaPor100g(soloHidratos)).isEqualByComparingTo("40");
        ResultadoPorcion resultado = CalculadoraPorcionEquivalente.evaluar(FRUTAS, soloHidratos, new BigDecimal("150"));
        assertThat(resultado.aporte().proteinaG()).isNull();
        assertThat(resultado.aporte().energiaKcal()).isEqualByComparingTo("60");
        assertThat(resultado.seAlejaDelPromedio()).isFalse();
    }
}
