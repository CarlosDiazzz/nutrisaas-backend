package mx.nutrisaas.invitaciones.service;

import mx.nutrisaas.invitaciones.dto.InvitacionRequest;
import mx.nutrisaas.invitaciones.dto.InvitacionResponse;

/** Invitaciones a la app móvil, desde el expediente del paciente. Todo opera sobre el consultorio del JWT. */
public interface InvitacionService {

    InvitacionResponse obtenerEstado(Long pacienteId);

    /**
     * Crea la invitación y envía el correo. Revoca la pendiente anterior en la misma transacción.
     * Si el paciente ya tiene cuenta, es un restablecimiento de acceso y el correo debe ser el de esa cuenta.
     */
    InvitacionResponse invitar(Long pacienteId, InvitacionRequest solicitud);

    /** Revoca la invitación pendiente; sin invitación pendiente no hace nada. */
    void revocar(Long pacienteId);
}
