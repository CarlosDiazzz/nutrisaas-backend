package mx.nutrisaas.apppaciente;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import mx.nutrisaas.apppaciente.service.impl.InicioPacienteServiceImpl;
import mx.nutrisaas.planes.dto.MenuResponse;
import org.junit.jupiter.api.Test;

class UnirNombresTest {

    private static MenuResponse.Alimento alimento(String nombre) {
        return new MenuResponse.Alimento(1L, nombre, BigDecimal.ONE, "1 pieza", BigDecimal.ONE, "pieza", (short) 1, true, List.of());
    }

    @Test
    void unSoloAlimentoSeEscribeTalCual() {
        assertThat(InicioPacienteServiceImpl.unirNombres(List.of(alimento("Manzana")))).isEqualTo("Manzana");
    }

    @Test
    void dosAlimentosSeUnenConY() {
        assertThat(InicioPacienteServiceImpl.unirNombres(List.of(alimento("Manzana"), alimento("Almendras"))))
                .isEqualTo("Manzana y Almendras");
    }

    @Test
    void tresOMasSeSeparanConComasYElUltimoConY() {
        assertThat(InicioPacienteServiceImpl.unirNombres(List.of(alimento("Huevo"), alimento("Tortilla"), alimento("Jitomate"))))
                .isEqualTo("Huevo, Tortilla y Jitomate");
    }
}
