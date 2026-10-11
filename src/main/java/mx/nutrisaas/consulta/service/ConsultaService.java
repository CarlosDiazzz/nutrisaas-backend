package mx.nutrisaas.consulta.service;

import java.time.Instant;
import mx.nutrisaas.consulta.dto.ConsultaRequest;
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
}
