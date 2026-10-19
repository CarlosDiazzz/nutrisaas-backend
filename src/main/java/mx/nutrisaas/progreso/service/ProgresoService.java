package mx.nutrisaas.progreso.service;

import mx.nutrisaas.progreso.dto.ProgresoResponse;
import mx.nutrisaas.progreso.dto.RangoProgreso;

/** Progreso de peso para la app del paciente y para la web del nutriólogo: la misma serie, dos entradas. */
public interface ProgresoService {

    /** El del paciente autenticado, que sale solo del JWT. */
    ProgresoResponse delPacienteAutenticado(RangoProgreso rango);

    /** El de un paciente del consultorio del nutriólogo; uno de otro consultorio responde 404. */
    ProgresoResponse deUnPaciente(Long pacienteId, RangoProgreso rango);
}
