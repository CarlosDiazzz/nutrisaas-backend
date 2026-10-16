package mx.nutrisaas.calculos.dominio;

/** Datos que el motor de cálculo no acepta (porcentajes que no suman, kcal fuera de rango, fórmula desconocida). */
public class CalculoInvalidoException extends RuntimeException {

    public CalculoInvalidoException(String mensaje) {
        super(mensaje);
    }
}
