package mx.nutrisaas.calculos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import mx.nutrisaas.calculos.dominio.CalculadoraEnergia;
import mx.nutrisaas.calculos.dominio.CalculoInvalidoException;
import mx.nutrisaas.calculos.dominio.CatalogoFormulasGeb;
import mx.nutrisaas.calculos.dominio.FormulaGeb;
import mx.nutrisaas.calculos.dominio.HarrisBenedict;
import mx.nutrisaas.calculos.dominio.HarrisBenedictRevisada;
import mx.nutrisaas.calculos.dominio.MifflinStJeor;
import mx.nutrisaas.calculos.dominio.Sexo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class FormulasGebTest {

    private static final CatalogoFormulasGeb CATALOGO =
            new CatalogoFormulasGeb(List.of(new HarrisBenedict(), new HarrisBenedictRevisada(), new MifflinStJeor()));

    private static BigDecimal geb(String codigo, Sexo sexo, String peso, String talla, int edad) {
        return CATALOGO.porCodigo(codigo).calcular(sexo, new BigDecimal(peso), new BigDecimal(talla), edad);
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
        // Ana López Ruiz: mujer, 31 años, 68.5 kg, 162.0 cm
        "MIFFLIN_ST_JEOR, 1381.5",
        "HARRIS_BENEDICT_REVISADA, 1448.7",
        "HARRIS_BENEDICT, 1464.9"
    })
    void deberiaCalcularElGebDeAna(String codigo, String esperado) {
        BigDecimal resultado = geb(codigo, Sexo.MUJER, "68.5", "162.0", 31);

        assertThat(resultado.setScale(1, RoundingMode.HALF_UP)).isEqualByComparingTo(esperado);
    }

    @ParameterizedTest(name = "{0}: {1} (sin redondear {2})")
    @CsvSource({
        // Jorge Santiago Cruz: hombre, 40 años, 80.0 kg, 175.0 cm
        "MIFFLIN_ST_JEOR, 1698.8, 1698.75",
        "HARRIS_BENEDICT, 1772.0, 1771.9785",
        "HARRIS_BENEDICT_REVISADA, 1772.9, 1772.867"
    })
    void deberiaCalcularElGebDeJorge(String codigo, String esperado, String sinRedondear) {
        BigDecimal resultado = geb(codigo, Sexo.HOMBRE, "80.0", "175.0", 40);

        assertThat(resultado).isEqualByComparingTo(sinRedondear);
        assertThat(resultado.setScale(1, RoundingMode.HALF_UP)).isEqualByComparingTo(esperado);
    }

    @Test
    void deberiaCalcularElGetDeAnaConElGebSinRedondear() {
        BigDecimal get = CalculadoraEnergia.get(geb("MIFFLIN_ST_JEOR", Sexo.MUJER, "68.5", "162.0", 31), new BigDecimal("1.55"));

        assertThat(get.setScale(1, RoundingMode.HALF_UP)).isEqualByComparingTo("2141.3");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.99", "2.51", "0", "-1"})
    void noDeberiaCalcularElGetConUnFactorFueraDeRango(String factor) {
        assertThatThrownBy(() -> CalculadoraEnergia.get(new BigDecimal("1500"), new BigDecimal(factor)))
                .isInstanceOf(CalculoInvalidoException.class)
                .hasMessageContaining("1.00 y 2.50");
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.00", "2.50"})
    void deberiaAceptarLosLimitesDelFactor(String factor) {
        assertThat(CalculadoraEnergia.get(new BigDecimal("1000"), new BigDecimal(factor))).isNotNull();
    }

    @Test
    void unCodigoDesconocidoDeberiaLanzarLaExcepcion() {
        assertThatThrownBy(() -> CATALOGO.porCodigo("INVENTADA"))
                .isInstanceOf(CalculoInvalidoException.class)
                .hasMessageContaining("INVENTADA");
    }

    @Test
    void elCatalogoDeberiaResolverTodasLasFormulasSinModificarse() {
        // Una fórmula nueva solo se registra: el catálogo y las demás fórmulas no cambian.
        FormulaGeb constante = new FormulaGeb() {
            @Override
            public String codigo() {
                return "CONSTANTE";
            }

            @Override
            public String nombre() {
                return "Constante de prueba";
            }

            @Override
            public BigDecimal calcular(Sexo sexo, BigDecimal pesoKg, BigDecimal tallaCm, int edadAnios) {
                return new BigDecimal("1500");
            }
        };
        CatalogoFormulasGeb ampliado = new CatalogoFormulasGeb(List.of(new MifflinStJeor(), constante));

        assertThat(ampliado.todas()).extracting(FormulaGeb::codigo).containsExactly("MIFFLIN_ST_JEOR", "CONSTANTE");
        assertThat(ampliado.porCodigo("CONSTANTE").nombre()).isEqualTo("Constante de prueba");
        assertThat(CATALOGO.todas()).extracting(FormulaGeb::nombre).hasSize(3).allMatch(nombre -> !nombre.isBlank());
    }

    @Test
    void elSexoDeberiaConvertirseDesdeElCodigoDelPaciente() {
        assertThat(Sexo.deCodigo("F")).isEqualTo(Sexo.MUJER);
        assertThat(Sexo.deCodigo("M")).isEqualTo(Sexo.HOMBRE);
        assertThatThrownBy(() -> Sexo.deCodigo("X")).isInstanceOf(CalculoInvalidoException.class);
    }
}
