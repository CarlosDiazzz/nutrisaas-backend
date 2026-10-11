package mx.nutrisaas.shared.correo;

/** El correo no pudo entregarse al servidor de correo. */
public class CorreoNoEnviadoException extends RuntimeException {

    public CorreoNoEnviadoException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
