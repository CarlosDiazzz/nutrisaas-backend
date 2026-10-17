package mx.nutrisaas.paciente.service;

import java.util.Optional;
import mx.nutrisaas.paciente.dto.NivelActividadResponse;
import mx.nutrisaas.paciente.dto.ExpedienteRequest;
import mx.nutrisaas.paciente.dto.ExpedienteResponse;

public interface ExpedienteService {

    /** Consulta el expediente y lo registra en la bitácora. */
    ExpedienteResponse obtener(Long pacienteId);

    ExpedienteResponse actualizar(Long pacienteId, ExpedienteRequest solicitud);

    /**
     * Nivel de actividad del expediente con su factor sugerido, sin registrar la consulta en la bitácora
     * (lo usa el cálculo del requerimiento, que no muestra el expediente).
     */
    Optional<NivelActividadResponse> nivelActividad(Long pacienteId);
}
