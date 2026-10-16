package mx.nutrisaas.shared.concurrencia;

import java.sql.SQLException;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongConsumer;
import java.util.function.Supplier;
import mx.nutrisaas.shared.exception.ConflictoException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Component;

/**
 * Repite una operación completa cuando PostgreSQL la cancela por un conflicto de concurrencia
 * (deadlock {@code 40P01} o fallo de serialización {@code 40001}). Estas fallas son transitorias:
 * la otra transacción ya ganó y al repetir, el resultado correcto es el que da la restricción.
 *
 * <p><b>Debe envolver a la transacción, no estar dentro de ella:</b> una transacción cancelada por la base
 * ya no se puede seguir usando, así que cada intento abre una transacción nueva.
 */
@Component
public class ReintentoPorConflicto {

    static final String MENSAJE_AGOTADO =
            "No se pudo completar la operación por un conflicto simultáneo; intenta de nuevo.";

    private static final Logger log = LoggerFactory.getLogger(ReintentoPorConflicto.class);
    private static final int MAXIMO_DE_INTENTOS = 3;
    private static final long ESPERA_MINIMA_MS = 20;
    private static final long ESPERA_MAXIMA_MS = 80;
    private static final String SQLSTATE_DEADLOCK = "40P01";
    private static final String SQLSTATE_FALLO_DE_SERIALIZACION = "40001";

    private final LongConsumer espera;

    public ReintentoPorConflicto() {
        this(ReintentoPorConflicto::dormir);
    }

    /** Para pruebas: permite no esperar de verdad. */
    ReintentoPorConflicto(LongConsumer espera) {
        this.espera = espera;
    }

    /**
     * @param operacion operación completa, incluida su transacción; se llama hasta 3 veces
     * @throws ConflictoException (409) si se agotan los intentos
     */
    public <T> T ejecutar(Supplier<T> operacion) {
        for (int intento = 1; ; intento++) {
            try {
                return operacion.get();
            } catch (RuntimeException ex) {
                if (!esConflictoDeConcurrencia(ex)) {
                    throw ex;
                }
                if (intento == MAXIMO_DE_INTENTOS) {
                    log.warn("Conflicto de concurrencia: se agotaron los {} intentos", MAXIMO_DE_INTENTOS);
                    throw new ConflictoException(MENSAJE_AGOTADO);
                }
                log.info("Conflicto de concurrencia (intento {} de {}); se reintenta", intento, MAXIMO_DE_INTENTOS);
                espera.accept(ThreadLocalRandom.current().nextLong(ESPERA_MINIMA_MS, ESPERA_MAXIMA_MS + 1));
            }
        }
    }

    /** {@code true} si algún eslabón de la cadena de causas es un bloqueo cancelado o un SQLSTATE 40P01 / 40001. */
    public static boolean esConflictoDeConcurrencia(Throwable error) {
        for (Throwable actual = error; actual != null; actual = actual.getCause()) {
            if (actual instanceof PessimisticLockingFailureException) {
                return true;
            }
            if (actual instanceof SQLException sql && esSqlStateDeConflicto(sql.getSQLState())) {
                return true;
            }
            if (actual.getCause() == actual) {
                break;
            }
        }
        return false;
    }

    private static boolean esSqlStateDeConflicto(String sqlState) {
        return SQLSTATE_DEADLOCK.equals(sqlState) || SQLSTATE_FALLO_DE_SERIALIZACION.equals(sqlState);
    }

    private static void dormir(long milisegundos) {
        try {
            Thread.sleep(milisegundos);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
