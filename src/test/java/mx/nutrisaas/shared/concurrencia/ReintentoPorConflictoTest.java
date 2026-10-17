package mx.nutrisaas.shared.concurrencia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import mx.nutrisaas.shared.exception.ConflictoException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DeadlockLoserDataAccessException;

class ReintentoPorConflictoTest {

    private final List<Long> esperas = new ArrayList<>();
    private final ReintentoPorConflicto reintento = new ReintentoPorConflicto(esperas::add);

    private static RuntimeException deadlock() {
        return new CannotAcquireLockException("deadlock", new SQLException("deadlock detected", "40P01"));
    }

    @Test
    void deberiaDevolverElResultadoSinEsperarSiNoHayConflicto() {
        AtomicInteger llamadas = new AtomicInteger();

        String resultado = reintento.ejecutar(() -> {
            llamadas.incrementAndGet();
            return "listo";
        });

        assertThat(resultado).isEqualTo("listo");
        assertThat(llamadas).hasValue(1);
        assertThat(esperas).isEmpty();
    }

    @Test
    void deberiaRepetirLaOperacionCompletaHastaQueSePuedaCompletar() {
        AtomicInteger llamadas = new AtomicInteger();

        String resultado = reintento.ejecutar(() -> {
            if (llamadas.incrementAndGet() < 3) {
                throw deadlock();
            }
            return "listo";
        });

        assertThat(resultado).isEqualTo("listo");
        assertThat(llamadas).hasValue(3);
        assertThat(esperas).hasSize(2);
    }

    @Test
    void deberiaEsperarUnTiempoCortoYAleatorioEntreIntentos() {
        AtomicInteger llamadas = new AtomicInteger();

        reintento.ejecutar(() -> {
            if (llamadas.incrementAndGet() < 3) {
                throw deadlock();
            }
            return null;
        });

        assertThat(esperas).allSatisfy(espera -> assertThat(espera).isBetween(20L, 80L));
    }

    @Test
    void deberiaResponder409CuandoSeAgotanLosTresIntentos() {
        AtomicInteger llamadas = new AtomicInteger();

        assertThatThrownBy(() -> reintento.ejecutar(() -> {
                    llamadas.incrementAndGet();
                    throw deadlock();
                }))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("No se pudo completar la operación por un conflicto simultáneo; intenta de nuevo.");
        assertThat(llamadas).hasValue(3);
    }

    @Test
    void deberiaReintentarTambienPorFalloDeSerializacionYBloqueosPesimistas() {
        AtomicInteger llamadas = new AtomicInteger();

        reintento.ejecutar(() -> {
            int intento = llamadas.incrementAndGet();
            if (intento == 1) {
                throw new RuntimeException("envoltura", new SQLException("could not serialize access", "40001"));
            }
            if (intento == 2) {
                throw new DeadlockLoserDataAccessException("perdió el deadlock", null);
            }
            return null;
        });

        assertThat(llamadas).hasValue(3);
    }

    @Test
    void noDeberiaReintentarOtrosErroresYDebeRelanzarlosTalCual() {
        AtomicInteger llamadas = new AtomicInteger();
        DataIntegrityViolationException original =
                new DataIntegrityViolationException("empalme", new SQLException("exclusion", "23P01"));

        assertThatThrownBy(() -> reintento.ejecutar(() -> {
                    llamadas.incrementAndGet();
                    throw original;
                }))
                .isSameAs(original);
        assertThat(llamadas).hasValue(1);
        assertThat(esperas).isEmpty();
    }

    @Test
    void deberiaDetectarElSqlStateAunqueEsteEnLoProfundoDeLaCadenaDeCausas() {
        Throwable error = new RuntimeException("a", new IllegalStateException("b", new SQLException("x", "40P01")));

        assertThat(ReintentoPorConflicto.esConflictoDeConcurrencia(error)).isTrue();
        assertThat(ReintentoPorConflicto.esConflictoDeConcurrencia(new SQLException("x", "23505"))).isFalse();
        assertThat(ReintentoPorConflicto.esConflictoDeConcurrencia(new RuntimeException("sin causa"))).isFalse();
    }
}
