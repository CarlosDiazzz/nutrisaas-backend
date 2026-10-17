package mx.nutrisaas.shared.exception;

/** La petición no trae credenciales válidas (responde 401). */
public class NoAutenticadoException extends RuntimeException {

    public NoAutenticadoException(String mensaje) {
        super(mensaje);
    }
}
