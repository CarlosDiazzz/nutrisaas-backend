package mx.nutrisaas.shared.exception;

/**
 * Se lanza cuando un recurso solicitado no existe o no pertenece al consultorio actual.
 * El mensaje debe estar en español y sin detalles técnicos: se muestra al usuario.
 */
public class RecursoNoEncontradoException extends RuntimeException {

    public RecursoNoEncontradoException(String mensaje) {
        super(mensaje);
    }
}
