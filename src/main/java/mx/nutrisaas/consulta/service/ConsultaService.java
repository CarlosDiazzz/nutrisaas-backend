package mx.nutrisaas.consulta.service;

import mx.nutrisaas.consulta.dto.ConsultaRequest;
import mx.nutrisaas.consulta.dto.ConsultaResponse;
import mx.nutrisaas.shared.dto.PaginaResponse;

public interface ConsultaService {

    PaginaResponse<ConsultaResponse> listar(Long pacienteId, int pagina, int tamano);

    /** Crea la consulta con su medición en una transacción. */
    ConsultaResponse registrar(Long pacienteId, ConsultaRequest solicitud);
}
