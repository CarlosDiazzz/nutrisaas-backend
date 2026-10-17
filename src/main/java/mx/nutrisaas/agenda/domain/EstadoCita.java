package mx.nutrisaas.agenda.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Estados de una cita y sus transiciones válidas. ATENDIDA, CANCELADA y NO_ASISTIO son finales.
 */
public enum EstadoCita {
    PROGRAMADA,
    CONFIRMADA,
    ATENDIDA,
    CANCELADA,
    NO_ASISTIO;

    private static final Set<EstadoCita> DESDE_PROGRAMADA = EnumSet.of(CONFIRMADA, CANCELADA, NO_ASISTIO, ATENDIDA);
    private static final Set<EstadoCita> DESDE_CONFIRMADA = EnumSet.of(CANCELADA, NO_ASISTIO, ATENDIDA);

    public boolean puedePasarA(EstadoCita destino) {
        return switch (this) {
            case PROGRAMADA -> DESDE_PROGRAMADA.contains(destino);
            case CONFIRMADA -> DESDE_CONFIRMADA.contains(destino);
            case ATENDIDA, CANCELADA, NO_ASISTIO -> false;
        };
    }

    /** Solo las citas pendientes (programadas o confirmadas) se pueden reprogramar y reciben recordatorio. */
    public boolean estaPendiente() {
        return this == PROGRAMADA || this == CONFIRMADA;
    }
}
