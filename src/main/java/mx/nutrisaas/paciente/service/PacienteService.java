package mx.nutrisaas.paciente.service;

import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.paciente.dto.PacienteCreacionRequest;
import mx.nutrisaas.paciente.dto.PacienteEdicionRequest;
import mx.nutrisaas.paciente.dto.PacienteResponse;
import mx.nutrisaas.paciente.dto.PacienteResumenResponse;
import mx.nutrisaas.shared.dto.PaginaResponse;

public interface PacienteService {

    PaginaResponse<PacienteResumenResponse> listar(String texto, EstadoPaciente estado, int pagina, int tamano);

    /** Crea paciente, expediente vacío y consentimiento de privacidad en una transacción. */
    PacienteResponse crear(PacienteCreacionRequest solicitud);

    PacienteResponse obtener(Long id);

    PacienteResponse actualizar(Long id, PacienteEdicionRequest solicitud);

    /** Baja lógica: el paciente y su historial se conservan. */
    void darDeBaja(Long id);

    /**
     * Paciente del consultorio del usuario autenticado. Uno de otro consultorio responde 404
     * y queda registrado en la bitácora como acceso denegado.
     */
    Paciente obtenerDelConsultorio(Long id);
}
