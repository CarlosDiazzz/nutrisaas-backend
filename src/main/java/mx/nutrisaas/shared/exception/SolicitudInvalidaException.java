package mx.nutrisaas.shared.exception;

/** La petición es sintácticamente válida pero su contenido no se puede aceptar (responde 400). */
public class SolicitudInvalidaException extends RuntimeException {

    public SolicitudInvalidaException(String mensaje) {
        super(mensaje);
    }
}
