package mx.nutrisaas.consulta.service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import mx.nutrisaas.consulta.domain.Consulta;
import mx.nutrisaas.consulta.dto.ConsultaRequest;
import mx.nutrisaas.consulta.dto.MedicionParaCalculo;
import mx.nutrisaas.consulta.dto.ConsultaResponse;
import mx.nutrisaas.shared.dto.PaginaResponse;

public interface ConsultaService {

    PaginaResponse<ConsultaResponse> listar(Long pacienteId, int pagina, int tamano);

    /** Consultas del consultorio en [desde, hasta). */
    long contar(Instant desde, Instant hasta);

    /**
     * Crea la consulta con su medición en una transacción. Si trae {@code citaId}, la cita pasa a
     * ATENDIDA en esa misma transacción.
     */
    ConsultaResponse registrar(Long pacienteId, ConsultaRequest solicitud);

    /**
     * Medición con la que se calcula un requerimiento. Sin {@code consultaId} usa la consulta más reciente.
     *
     * @throws mx.nutrisaas.shared.exception.RecursoNoEncontradoException si el paciente o la consulta no son del consultorio
     * @throws mx.nutrisaas.shared.exception.ReglaDeNegocioException si el paciente no tiene consultas
     */
    MedicionParaCalculo medicionParaCalculo(Long pacienteId, Long consultaId);

    /** La consulta más reciente del paciente, con su medición. Opera con el consultorio dado, sin {@code TenantContext}. */
    Optional<Consulta> ultimaDelPaciente(Long consultorioId, Long pacienteId);

    /** Todas las consultas del paciente con su medición, de la más antigua a la más reciente. Sin {@code TenantContext}. */
    List<Consulta> historialDelPaciente(Long consultorioId, Long pacienteId);
}
