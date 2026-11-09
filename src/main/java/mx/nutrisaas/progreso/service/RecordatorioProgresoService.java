package mx.nutrisaas.progreso.service;

/** Recordatorio semanal de registrar el peso (HU-28). */
public interface RecordatorioProgresoService {

    /**
     * Crea la notificación PROGRESO de los pacientes con cuenta y plan vigente que no registraron su peso en los
     * últimos 7 días, en el día y la hora configurados de la zona de su consultorio. Varias ejecuciones simultáneas
     * o repetidas en la misma semana no avisan dos veces.
     *
     * @return cantidad de avisos creados
     */
    int enviarPendientes();
}
