package mx.nutrisaas.admin.muestra;

import mx.nutrisaas.paciente.repository.PacienteRepository;

/**
 * Solo la usa {@code ArquitecturaAdminTest} para demostrar que la regla de arquitectura detecta una dependencia prohibida:
 * un módulo de administración que lee pacientes. Está en las pruebas y la regla real no la analiza.
 */
public class ClaseQueViolaLaRegla {

    private PacienteRepository pacientes;

    public PacienteRepository getPacientes() {
        return pacientes;
    }
}
