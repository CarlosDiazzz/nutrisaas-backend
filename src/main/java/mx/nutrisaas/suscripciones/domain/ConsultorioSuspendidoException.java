package mx.nutrisaas.suscripciones.domain;

import mx.nutrisaas.shared.exception.ErrorConCodigoException;
import org.springframework.http.HttpStatus;

/** Los nutriólogos de un consultorio suspendido no pueden iniciar sesión ni usar un token vigente. */
public class ConsultorioSuspendidoException extends ErrorConCodigoException {

    public static final String CODIGO = "CONSULTORIO_SUSPENDIDO";

    public ConsultorioSuspendidoException(String correoDeSoporte) {
        super(
                HttpStatus.FORBIDDEN,
                CODIGO,
                "Consultorio suspendido",
                "consultorio-suspendido",
                "Este consultorio está suspendido. Escribe a %s.".formatted(correoDeSoporte));
    }
}
