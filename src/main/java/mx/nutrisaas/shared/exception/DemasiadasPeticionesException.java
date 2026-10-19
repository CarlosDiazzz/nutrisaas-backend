package mx.nutrisaas.shared.exception;

/** Se superó el límite de intentos permitido (responde 429). */
public class DemasiadasPeticionesException extends RuntimeException {

    public DemasiadasPeticionesException(String mensaje) {
        super(mensaje);
    }
}
