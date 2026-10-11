package mx.nutrisaas.paciente.service;

import java.util.List;
import mx.nutrisaas.paciente.dto.NivelActividadResponse;

public interface NivelActividadService {

    List<NivelActividadResponse> listar();
}
