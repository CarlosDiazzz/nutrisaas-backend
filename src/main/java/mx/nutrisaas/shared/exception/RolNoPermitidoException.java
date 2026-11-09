package mx.nutrisaas.shared.exception;

/** La cuenta es válida pero su rol no puede usar esta puerta de entrada; el mensaje se muestra al usuario (responde 403). */
public class RolNoPermitidoException extends RuntimeException {

    public RolNoPermitidoException(String mensaje) {
        super(mensaje);
    }
}
