package mx.nutrisaas.shared.exception;

/**
 * Se lanza cuando el usuario no tiene permiso para realizar la operación.
 * El mensaje debe estar en español y sin detalles técnicos: se muestra al usuario.
 */
public class AccesoDenegadoException extends RuntimeException {

    public AccesoDenegadoException(String mensaje) {
        super(mensaje);
    }
}
