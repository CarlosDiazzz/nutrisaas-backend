package mx.nutrisaas.calculos;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import mx.nutrisaas.calculos.dominio.CalculadoraImc;
import mx.nutrisaas.calculos.dominio.ClasificacionImc;
import mx.nutrisaas.calculos.dominio.Imc;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CalculadoraImcTest {

    @Test
    void deberiaCalcularElImcDeAnaConUnDecimal() {
        Imc imc = CalculadoraImc.calcular(new BigDecimal("68.5"), new BigDecimal("162.0"));

        assertThat(imc.valor()).isEqualByComparingTo("26.1");
        assertThat(imc.clasificacion()).isEqualTo(ClasificacionImc.PREOBESIDAD);
        assertThat(CalculadoraImc.imc(new BigDecimal("68.5"), new BigDecimal("162.0"))).isEqualByComparingTo("26.1");
    }

    @ParameterizedTest(name = "IMC {0} → {1}")
    @CsvSource({
        "18.49, BAJO_PESO",
        "18.5, NORMAL",
        "24.99, NORMAL",
        "25.0, PREOBESIDAD",
        "29.99, PREOBESIDAD",
        "30.0, OBESIDAD_I",
        "34.99, OBESIDAD_I",
        "35.0, OBESIDAD_II",
        "39.99, OBESIDAD_II",
        "40.0, OBESIDAD_III",
        "55.0, OBESIDAD_III"
    })
    void deberiaClasificarSegunLosLimitesDeLaOms(String imc, ClasificacionImc esperada) {
        assertThat(CalculadoraImc.clasificar(new BigDecimal(imc))).isEqualTo(esperada);
    }

    @Test
    void deberiaClasificarConElValorRedondeadoQueVeElNutriologo() {
        // 24.95 se muestra como 25.0, así que debe clasificarse como preobesidad.
        Imc imc = CalculadoraImc.calcular(new BigDecimal("24.95"), new BigDecimal("100.0"));

        assertThat(imc.valor()).isEqualByComparingTo("25.0");
        assertThat(imc.clasificacion()).isEqualTo(ClasificacionImc.PREOBESIDAD);
    }

    @Test
    void deberiaCalcularBajoPesoYObesidadSeveraConMedidasReales() {
        assertThat(CalculadoraImc.calcular(new BigDecimal("45.0"), new BigDecimal("170.0")).clasificacion())
                .isEqualTo(ClasificacionImc.BAJO_PESO);
        assertThat(CalculadoraImc.calcular(new BigDecimal("130.0"), new BigDecimal("170.0")).clasificacion())
                .isEqualTo(ClasificacionImc.OBESIDAD_III);
    }

    @ParameterizedTest(name = "{0} → etiqueta {1}, insignia {2}")
    @CsvSource({
        "BAJO_PESO, Bajo peso, info",
        "NORMAL, Normal, ok",
        "PREOBESIDAD, Preobesidad, aviso",
        "OBESIDAD_I, Obesidad I, error",
        "OBESIDAD_II, Obesidad II, error",
        "OBESIDAD_III, Obesidad III, error"
    })
    void cadaClasificacionDeberiaTenerEtiquetaEnEspanolYVarianteDeInsignia(
            ClasificacionImc clasificacion, String etiqueta, String variante) {
        assertThat(clasificacion.etiqueta()).isEqualTo(etiqueta);
        assertThat(clasificacion.variante()).isEqualTo(variante);
    }
}
