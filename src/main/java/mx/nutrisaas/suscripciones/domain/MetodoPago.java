package mx.nutrisaas.suscripciones.domain;

/** Cómo pagó el consultorio. El pago en línea con tarjeta queda fuera del alcance: los pagos se registran a mano. */
public enum MetodoPago {
    TRANSFERENCIA,
    DEPOSITO,
    EFECTIVO,
    OTRO
}
