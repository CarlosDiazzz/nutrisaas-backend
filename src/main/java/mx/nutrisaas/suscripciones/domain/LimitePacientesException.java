package mx.nutrisaas.suscripciones.domain;

import mx.nutrisaas.shared.exception.ErrorConCodigoException;
import org.springframework.http.HttpStatus;

/** El consultorio ya tiene el máximo de pacientes activos que permite su plan. */
public class LimitePacientesException extends ErrorConCodigoException {

    public static final String CODIGO = "LIMITE_PACIENTES";

    public LimitePacientesException(int limite, String plan) {
        super(
                HttpStatus.CONFLICT,
                CODIGO,
                "Límite de pacientes",
                "limite-pacientes",
                "Llegaste al límite de %d pacientes activos de tu plan %s. Cambia de plan o da de baja pacientes que ya no atiendes."
                        .formatted(limite, plan));
    }
}
