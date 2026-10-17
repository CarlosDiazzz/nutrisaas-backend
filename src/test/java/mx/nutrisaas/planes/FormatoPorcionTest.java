package mx.nutrisaas.planes;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import mx.nutrisaas.planes.mapper.FormatoPorcion;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FormatoPorcionTest {

    @ParameterizedTest(name = "{0} × {1} eq de {2} → {3}")
    @CsvSource({
        "1, 2, pieza, 2 piezas",
        "1, 1, pieza, 1 pieza",
        "1, 3, pieza, 3 piezas",
        "0.5, 1, pieza, ½ pieza",
        "0.5, 1, taza, ½ taza",
        "0.5, 2, taza, 1 taza",
        "0.5, 3, taza, 1 ½ tazas",
        "0.33, 1, taza, ⅓ taza",
        "0.33, 2, taza, ⅔ taza",
        "0.33, 3, taza, 1 taza",
        "0.25, 1, taza, ¼ taza",
        "0.75, 1, taza, ¾ taza",
        "30, 2, gramo, 60 g",
        "40, 1, gramo, 40 g",
        "250, 1, mililitro, 250 ml",
        "1, 1, cucharadita, 1 cucharadita",
        "1, 2, cucharadita, 2 cucharaditas",
        "10, 1, pieza, 10 piezas",
        "0.33, 1, pieza, ⅓ pieza"
    })
    void deberiaFormatearConFraccionesLegibles(String cantidad, String equivalentes, String unidad, String esperado) {
        assertThat(FormatoPorcion.formatear(new BigDecimal(cantidad), new BigDecimal(equivalentes), unidad))
                .isEqualTo(esperado);
    }
}
