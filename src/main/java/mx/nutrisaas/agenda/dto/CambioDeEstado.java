package mx.nutrisaas.agenda.dto;

import mx.nutrisaas.agenda.domain.EstadoCita;

/** Estados que el usuario puede pedir. ATENDIDA solo se alcanza al guardar la consulta de la cita. */
public enum CambioDeEstado {
    CONFIRMADA(EstadoCita.CONFIRMADA),
    CANCELADA(EstadoCita.CANCELADA),
    NO_ASISTIO(EstadoCita.NO_ASISTIO);

    private final EstadoCita estado;

    CambioDeEstado(EstadoCita estado) {
        this.estado = estado;
    }

    public EstadoCita aEstado() {
        return estado;
    }
}
