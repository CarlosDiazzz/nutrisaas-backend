package mx.nutrisaas.suscripciones.domain;

/** Situación de un consultorio. Se calcula (nunca se guarda) con las fechas y el estado del consultorio. */
public enum SituacionSuscripcion {
    SUSPENDIDO,
    VENCIDA,
    PRUEBA_POR_VENCER,
    PRUEBA,
    POR_VENCER,
    AL_CORRIENTE;

    /** Con la suscripción vencida los nutriólogos solo pueden consultar. */
    public boolean esSoloLectura() {
        return this == VENCIDA;
    }
}
