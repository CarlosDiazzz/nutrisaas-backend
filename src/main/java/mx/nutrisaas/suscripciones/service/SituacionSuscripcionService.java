package mx.nutrisaas.suscripciones.service;

import mx.nutrisaas.suscripciones.domain.EstadoSuscripcion;

/** Situación de la suscripción de un consultorio, calculada con la fecha de su zona horaria y guardada 60 s en caché. */
public interface SituacionSuscripcionService {

    EstadoSuscripcion obtener(Long consultorioId);

    /**
     * Olvida el estado en caché del consultorio. Si hay una transacción en curso, lo hace al confirmarla, para
     * que otra petición no vuelva a guardar el estado anterior antes del commit.
     */
    void invalidar(Long consultorioId);
}
