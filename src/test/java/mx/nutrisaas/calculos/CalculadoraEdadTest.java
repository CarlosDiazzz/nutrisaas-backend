package mx.nutrisaas.calculos;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import mx.nutrisaas.calculos.dominio.CalculadoraEdad;
import org.junit.jupiter.api.Test;

class CalculadoraEdadTest {

    @Test
    void deberiaContarSoloLosAniosCumplidos() {
        LocalDate nacimiento = LocalDate.of(1995, 8, 20);

        assertThat(CalculadoraEdad.aniosCumplidos(nacimiento, LocalDate.of(2027, 2, 15))).isEqualTo(31);
        assertThat(CalculadoraEdad.aniosCumplidos(nacimiento, LocalDate.of(2027, 8, 19))).isEqualTo(31);
        assertThat(CalculadoraEdad.aniosCumplidos(nacimiento, LocalDate.of(2027, 8, 20))).isEqualTo(32);
    }

    @Test
    void deberiaManejarElCumpleanosDelDia29DeFebrero() {
        LocalDate nacimiento = LocalDate.of(2000, 2, 29);

        assertThat(CalculadoraEdad.aniosCumplidos(nacimiento, LocalDate.of(2027, 2, 28))).isEqualTo(26);
        assertThat(CalculadoraEdad.aniosCumplidos(nacimiento, LocalDate.of(2027, 3, 1))).isEqualTo(27);
    }
}
