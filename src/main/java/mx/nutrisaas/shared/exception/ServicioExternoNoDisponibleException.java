package mx.nutrisaas.shared.exception;

/** Una fuente externa no respondió, alcanzó su límite o no está configurada (responde 503, nunca 500). */
public class ServicioExternoNoDisponibleException extends RuntimeException {

    public static final String MENSAJE = "La base de alimentos externa no está disponible; intenta más tarde.";

    public ServicioExternoNoDisponibleException() {
        super(MENSAJE);
    }

    public ServicioExternoNoDisponibleException(String mensaje) {
        super(mensaje);
    }

    public ServicioExternoNoDisponibleException(Throwable causa) {
        super(MENSAJE, causa);
    }
}
