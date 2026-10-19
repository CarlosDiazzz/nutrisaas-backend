package mx.nutrisaas.progreso.service;

import java.time.ZoneId;
import java.util.Optional;
import mx.nutrisaas.progreso.dto.PesoRegistrado;

/** Peso del paciente combinando lo que midió el nutriólogo en consulta y lo que registró él mismo. */
public interface ProgresoPacienteService {

    /**
     * El peso más reciente, sea de una consulta o de un registro del paciente; en un mismo día gana el del
     * paciente, que es el más fresco. Opera con el consultorio dado, sin {@code TenantContext}.
     *
     * @param zona zona horaria del consultorio, para fechar las consultas
     */
    Optional<PesoRegistrado> ultimoPeso(Long consultorioId, Long pacienteId, ZoneId zona);
}
