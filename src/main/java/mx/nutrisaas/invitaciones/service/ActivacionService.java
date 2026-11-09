package mx.nutrisaas.invitaciones.service;

import mx.nutrisaas.auth.dto.SesionMovilResponse;
import mx.nutrisaas.invitaciones.dto.ActivarCuentaRequest;

/** Activación pública de la cuenta del paciente con el código de su invitación. */
public interface ActivacionService {

    /**
     * Crea la cuenta (o restablece la contraseña de la existente), la enlaza con el paciente, marca la
     * invitación como aceptada y abre la sesión móvil, todo en una transacción.
     *
     * @param ip dirección del cliente, para limitar los intentos fallidos
     */
    SesionMovilResponse activar(ActivarCuentaRequest solicitud, String ip);
}
