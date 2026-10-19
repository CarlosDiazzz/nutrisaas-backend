package mx.nutrisaas.apppaciente.service.impl;

import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.paciente.service.CuentaPacienteService;
import mx.nutrisaas.shared.exception.AccesoDenegadoException;
import mx.nutrisaas.shared.tenant.TenantContext;

/** El paciente de la petición: sale del JWT y debe seguir activo (un paciente dado de baja pierde el acceso). */
final class PacienteActual {

    private PacienteActual() {}

    static Paciente obtener(CuentaPacienteService cuentas) {
        Paciente paciente = cuentas.obtener(TenantContext.consultorioIdActual(), TenantContext.pacienteIdActual());
        if (!paciente.estaActivo()) {
            throw new AccesoDenegadoException("El paciente está dado de baja.");
        }
        return paciente;
    }
}
