package mx.nutrisaas.shared.exception;

/**
 * Se lanza cuando una operación viola una regla de negocio (por ejemplo, empalme de citas).
 * El mensaje debe estar en español y sin detalles técnicos: se muestra al usuario.
 */
public class ReglaDeNegocioException extends RuntimeException {

    public ReglaDeNegocioException(String mensaje) {
        super(mensaje);
    }
}
