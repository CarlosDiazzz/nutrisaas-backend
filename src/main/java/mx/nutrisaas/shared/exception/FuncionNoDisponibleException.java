package mx.nutrisaas.shared.exception;

/** La función existe en la API pero todavía no está implementada (responde 501). */
public class FuncionNoDisponibleException extends RuntimeException {

    public FuncionNoDisponibleException(String mensaje) {
        super(mensaje);
    }
}
