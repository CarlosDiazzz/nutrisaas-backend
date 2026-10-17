package mx.nutrisaas.agenda.service;

/** Envío automático de recordatorios de citas por correo (HU-12). */
public interface RecordatorioService {

    /**
     * Envía el recordatorio de las citas que empiezan en las próximas horas y marca cada envío
     * en la misma transacción. Varias ejecuciones simultáneas no repiten un correo.
     *
     * @return cantidad de recordatorios enviados
     */
    int enviarPendientes();
}
