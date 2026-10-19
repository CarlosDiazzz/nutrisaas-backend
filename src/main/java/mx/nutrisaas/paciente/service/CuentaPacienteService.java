package mx.nutrisaas.paciente.service;

import java.util.Optional;
import mx.nutrisaas.paciente.domain.Paciente;

/**
 * Relación entre un paciente y su cuenta de la app móvil. Opera sin {@code TenantContext}: la usan los
 * flujos públicos (activación e inicio de sesión), donde el consultorio sale de la invitación o de la cuenta.
 */
public interface CuentaPacienteService {

    /** Paciente dueño de la cuenta, si la cuenta pertenece a uno. */
    Optional<Paciente> buscarPorCuenta(Long usuarioId);

    /** Paciente de un consultorio; uno de otro consultorio responde 404. */
    Paciente obtener(Long consultorioId, Long pacienteId);

    /**
     * Como {@link #obtener}, pero un paciente dado de baja pierde el acceso a la app (403) aunque su token siga
     * vigente.
     */
    Paciente obtenerActivo(Long consultorioId, Long pacienteId);

    /** Enlaza la cuenta con el paciente (a lo más una cuenta por paciente). */
    void vincular(Long consultorioId, Long pacienteId, Long usuarioId);
}
