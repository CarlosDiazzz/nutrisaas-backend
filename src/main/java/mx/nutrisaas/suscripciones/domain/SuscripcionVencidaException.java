package mx.nutrisaas.suscripciones.domain;

import mx.nutrisaas.shared.exception.ErrorConCodigoException;
import org.springframework.http.HttpStatus;

/** Un nutriólogo intentó escribir con la suscripción del consultorio vencida (solo lectura). */
public class SuscripcionVencidaException extends ErrorConCodigoException {

    public static final String CODIGO = "SUSCRIPCION_VENCIDA";

    public SuscripcionVencidaException() {
        super(
                HttpStatus.FORBIDDEN,
                CODIGO,
                "Suscripción vencida",
                "suscripcion-vencida",
                "Tu suscripción está vencida. Renueva tu plan para seguir registrando pacientes, consultas y planes.");
    }
}
