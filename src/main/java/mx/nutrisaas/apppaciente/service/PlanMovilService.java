package mx.nutrisaas.apppaciente.service;

import mx.nutrisaas.apppaciente.dto.PlanMovilResponse;

/** Plan vigente del paciente autenticado. El paciente sale solo del JWT. */
public interface PlanMovilService {

    /**
     * El plan que rige hoy (en la zona del consultorio) o {@code plan: null}. Un borrador, un plan programado
     * para después o uno ya finalizado no se muestran. Registra la consulta en la bitácora una vez por día.
     */
    PlanMovilResponse obtenerPlanVigente();
}
