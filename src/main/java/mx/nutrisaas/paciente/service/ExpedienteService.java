package mx.nutrisaas.paciente.service;

import mx.nutrisaas.paciente.dto.ExpedienteRequest;
import mx.nutrisaas.paciente.dto.ExpedienteResponse;

public interface ExpedienteService {

    /** Consulta el expediente y lo registra en la bitácora. */
    ExpedienteResponse obtener(Long pacienteId);

    ExpedienteResponse actualizar(Long pacienteId, ExpedienteRequest solicitud);
}
