package mx.nutrisaas.paciente.service;

import java.util.List;
import mx.nutrisaas.paciente.dto.AlergiaRequest;
import mx.nutrisaas.paciente.dto.AlergiaResponse;

public interface AlergiaService {

    List<AlergiaResponse> listar(Long pacienteId);

    AlergiaResponse agregar(Long pacienteId, AlergiaRequest solicitud);

    void quitar(Long pacienteId, Long alergiaId);
}
