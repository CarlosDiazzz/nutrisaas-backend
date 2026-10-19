package mx.nutrisaas.progreso.service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import mx.nutrisaas.progreso.dto.PesoRegistrado;
import mx.nutrisaas.progreso.dto.ProgresoResponse;
import mx.nutrisaas.progreso.dto.RangoProgreso;

/** Peso del paciente combinando lo que midió el nutriólogo en consulta y lo que registró él mismo. */
public interface ProgresoPacienteService {

    /**
     * El peso más reciente, sea de una consulta o de un registro del paciente; en un mismo día gana el del
     * paciente, que es el más fresco. Opera con el consultorio dado, sin {@code TenantContext}.
     *
     * @param zona zona horaria del consultorio, para fechar las consultas
     */
    Optional<PesoRegistrado> ultimoPeso(Long consultorioId, Long pacienteId, ZoneId zona);

    /**
     * La serie de peso del rango y su resumen. Une las consultas y los registros del paciente, ordenados por fecha.
     * Si dos puntos caen el mismo día, gana la consulta (la más reciente de ese día) y los demás van como
     * {@code oculto}: la gráfica no tiene dos puntos en la misma fecha. Los ocultos no cuentan en el resumen.
     * Opera con el consultorio dado, sin {@code TenantContext}: lo usan la app del paciente y la web del nutriólogo.
     *
     * @param hoy hoy en la zona del consultorio, desde donde se cuenta el rango
     */
    ProgresoResponse obtener(Long consultorioId, Long pacienteId, ZoneId zona, LocalDate hoy, RangoProgreso rango);
}
