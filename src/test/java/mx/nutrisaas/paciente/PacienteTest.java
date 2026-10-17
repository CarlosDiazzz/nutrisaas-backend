package mx.nutrisaas.paciente;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import mx.nutrisaas.paciente.domain.Paciente;
import org.junit.jupiter.api.Test;

class PacienteTest {

    private static Paciente nacidoEl(LocalDate fecha) {
        return new Paciente(1L, "Ana", "López", null, fecha, "F", null, null);
    }

    @Test
    void deberiaCumplirAniosElDiaDelCumpleanios() {
        Paciente paciente = nacidoEl(LocalDate.of(1990, 5, 20));

        assertThat(paciente.edadAl(LocalDate.of(2027, 5, 19))).isEqualTo(36);
        assertThat(paciente.edadAl(LocalDate.of(2027, 5, 20))).isEqualTo(37);
    }

    @Test
    void deberiaCalcularLaEdadDeQuienNacioUn29DeFebrero() {
        Paciente paciente = nacidoEl(LocalDate.of(2000, 2, 29));

        assertThat(paciente.edadAl(LocalDate.of(2027, 2, 28))).isEqualTo(26);
        assertThat(paciente.edadAl(LocalDate.of(2027, 3, 1))).isEqualTo(27);
    }

    @Test
    void deberiaArmarElNombreCompletoConYSinSegundoApellido() {
        assertThat(nacidoEl(LocalDate.of(1990, 1, 1)).nombreCompleto()).isEqualTo("Ana López");
        Paciente conSegundo = new Paciente(1L, "Ana", "López", "Ruiz", LocalDate.of(1990, 1, 1), "F", null, null);
        assertThat(conSegundo.nombreCompleto()).isEqualTo("Ana López Ruiz");
    }

    @Test
    void deberiaConservarLaPrimeraFechaDeBajaSiSeRepiteLaBaja() {
        Paciente paciente = nacidoEl(LocalDate.of(1990, 1, 1));
        Instant primera = Instant.parse("2027-02-15T10:00:00Z");

        paciente.darDeBaja(primera);
        paciente.darDeBaja(primera.plusSeconds(3600));

        assertThat(paciente.estaActivo()).isFalse();
        assertThat(paciente.getFechaBaja()).isEqualTo(primera);
    }
}
