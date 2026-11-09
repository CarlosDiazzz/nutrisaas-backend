package mx.nutrisaas.suscripciones.service;

/** Avisos por correo de que la suscripción está por vencer. */
public interface AvisoVencimientoService {

    /**
     * Avisa al nutriólogo responsable de cada consultorio al que, a las 8:00 de su zona horaria, le faltan 7, 1 o 0
     * días para vencer. Si corre dos veces el mismo día no duplica el correo.
     *
     * @return cuántos correos envió
     */
    int enviarPendientes();
}
