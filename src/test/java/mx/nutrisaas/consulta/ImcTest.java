package mx.nutrisaas.consulta;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import mx.nutrisaas.consulta.domain.ClasificacionImc;
import mx.nutrisaas.consulta.domain.Imc;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ImcTest {

    @Test
    void deberiaCalcularElImcConUnDecimal() {
        Imc imc = Imc.calcular(new BigDecimal("68.5"), new BigDecimal("162.0"));

        assertThat(imc.valor()).isEqualByComparingTo("26.1");
        assertThat(imc.clasificacion()).isEqualTo(ClasificacionImc.PREOBESIDAD);
    }

    @ParameterizedTest(name = "IMC {0} → {1}")
    @CsvSource({
        "18.4, BAJO_PESO",
        "18.5, NORMAL",
        "24.9, NORMAL",
        "25.0, PREOBESIDAD",
        "29.9, PREOBESIDAD",
        "30.0, OBESIDAD_I",
        "34.9, OBESIDAD_I",
        "35.0, OBESIDAD_II",
        "39.9, OBESIDAD_II",
        "40.0, OBESIDAD_III",
        "55.0, OBESIDAD_III"
    })
    void deberiaClasificarSegunLosLimitesDeLaOms(String imc, ClasificacionImc esperada) {
        assertThat(ClasificacionImc.de(new BigDecimal(imc))).isEqualTo(esperada);
    }

    @Test
    void deberiaClasificarConElValorRedondeadoQueVeElNutriologo() {
        // 24.95 se muestra como 25.0, así que debe clasificarse como preobesidad.
        Imc imc = Imc.calcular(new BigDecimal("24.95"), new BigDecimal("100.0"));

        assertThat(imc.valor()).isEqualByComparingTo("25.0");
        assertThat(imc.clasificacion()).isEqualTo(ClasificacionImc.PREOBESIDAD);
    }

    @Test
    void deberiaCalcularBajoPesoYObesidadSeveraConMedidasReales() {
        assertThat(Imc.calcular(new BigDecimal("45.0"), new BigDecimal("170.0")).clasificacion())
                .isEqualTo(ClasificacionImc.BAJO_PESO);
        assertThat(Imc.calcular(new BigDecimal("130.0"), new BigDecimal("170.0")).clasificacion())
                .isEqualTo(ClasificacionImc.OBESIDAD_III);
    }
}
