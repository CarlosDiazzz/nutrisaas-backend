package mx.nutrisaas.calculos.dominio;

import java.math.BigDecimal;

/** Gasto energético total: GET = GEB × factor de actividad. */
public final class CalculadoraEnergia {

    public static final BigDecimal FACTOR_MINIMO = new BigDecimal("1.00");
    public static final BigDecimal FACTOR_MAXIMO = new BigDecimal("2.50");

    private CalculadoraEnergia() {}

    /**
     * @param geb GEB sin redondear
     * @return GET sin redondear
     * @throws CalculoInvalidoException si el factor está fuera de 1.00–2.50
     */
    public static BigDecimal get(BigDecimal geb, BigDecimal factorActividad) {
        validarFactor(factorActividad);
        return geb.multiply(factorActividad);
    }

    /** @throws CalculoInvalidoException si el factor está fuera de 1.00–2.50 */
    public static void validarFactor(BigDecimal factorActividad) {
        if (factorActividad.compareTo(FACTOR_MINIMO) < 0 || factorActividad.compareTo(FACTOR_MAXIMO) > 0) {
            throw new CalculoInvalidoException("El factor de actividad debe estar entre 1.00 y 2.50.");
        }
    }
}
