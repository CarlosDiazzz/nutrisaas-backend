package mx.nutrisaas.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import mx.nutrisaas.agenda.domain.Cita;
import mx.nutrisaas.agenda.domain.EstadoCita;
import mx.nutrisaas.shared.exception.ConflictoException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EstadoCitaTest {

    private static final Instant INICIO = Instant.parse("2030-01-07T16:00:00Z");

    private static Cita citaEn(EstadoCita estado) {
        Cita cita = new Cita(1L, 2L, 3L, INICIO, INICIO.plusSeconds(2700), "Seguimiento");
        // Se llega al estado pasando por transiciones válidas.
        if (estado == EstadoCita.CONFIRMADA) cita.cambiarEstado(EstadoCita.CONFIRMADA);
        if (estado == EstadoCita.ATENDIDA) cita.cambiarEstado(EstadoCita.ATENDIDA);
        if (estado == EstadoCita.CANCELADA) cita.cambiarEstado(EstadoCita.CANCELADA);
        if (estado == EstadoCita.NO_ASISTIO) cita.cambiarEstado(EstadoCita.NO_ASISTIO);
        return cita;
    }

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource({
        "PROGRAMADA, CONFIRMADA",
        "PROGRAMADA, CANCELADA",
        "PROGRAMADA, NO_ASISTIO",
        "PROGRAMADA, ATENDIDA",
        "CONFIRMADA, CANCELADA",
        "CONFIRMADA, NO_ASISTIO",
        "CONFIRMADA, ATENDIDA"
    })
    void deberiaPermitirLasTransicionesDeLaTabla(EstadoCita origen, EstadoCita destino) {
        Cita cita = citaEn(origen);

        cita.cambiarEstado(destino);

        assertThat(cita.getEstado()).isEqualTo(destino);
    }

    @ParameterizedTest(name = "{0} → {1} no se permite")
    @CsvSource({
        "PROGRAMADA, PROGRAMADA",
        "CONFIRMADA, PROGRAMADA",
        "CONFIRMADA, CONFIRMADA",
        "ATENDIDA, CONFIRMADA",
        "ATENDIDA, CANCELADA",
        "CANCELADA, CONFIRMADA",
        "CANCELADA, PROGRAMADA",
        "CANCELADA, ATENDIDA",
        "NO_ASISTIO, CANCELADA",
        "NO_ASISTIO, ATENDIDA"
    })
    void deberiaRechazarCualquierOtraTransicionConConflicto(EstadoCita origen, EstadoCita destino) {
        Cita cita = citaEn(origen);

        assertThatThrownBy(() -> cita.cambiarEstado(destino)).isInstanceOf(ConflictoException.class);
        assertThat(cita.getEstado()).isEqualTo(origen);
    }

    @Test
    void deberiaReprogramarSoloInicioYFinYReiniciarElRecordatorio() {
        Cita cita = citaEn(EstadoCita.CONFIRMADA);
        Instant nuevoInicio = INICIO.plusSeconds(86_400);

        cita.reprogramar(nuevoInicio, nuevoInicio.plusSeconds(1800));

        assertThat(cita.getInicio()).isEqualTo(nuevoInicio);
        assertThat(cita.getFin()).isEqualTo(nuevoInicio.plusSeconds(1800));
        assertThat(cita.getEstado()).isEqualTo(EstadoCita.CONFIRMADA);
        assertThat(cita.getMotivo()).isEqualTo("Seguimiento");
        assertThat(cita.getRecordatorioEnviadoEn()).isNull();
    }

    @ParameterizedTest
    @CsvSource({"ATENDIDA", "CANCELADA", "NO_ASISTIO"})
    void noDeberiaReprogramarUnaCitaTerminada(EstadoCita estado) {
        Cita cita = citaEn(estado);

        assertThatThrownBy(() -> cita.reprogramar(INICIO.plusSeconds(60), INICIO.plusSeconds(3600)))
                .isInstanceOf(ConflictoException.class);
    }
}
