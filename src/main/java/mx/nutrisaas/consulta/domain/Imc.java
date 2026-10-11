package mx.nutrisaas.consulta.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Índice de masa corporal. No se almacena: se calcula con el peso y la talla de la medición.
 *
 * @param valor IMC con un decimal
 * @param clasificacion categoría de la OMS
 */
public record Imc(BigDecimal valor, ClasificacionImc clasificacion) {

    private static final BigDecimal CM_POR_METRO = new BigDecimal("100");
    private static final int DECIMALES_INTERNOS = 6;
    private static final int DECIMALES_IMC = 1;

    /**
     * @param pesoKg peso en kilogramos
     * @param tallaCm talla en centímetros
     */
    public static Imc calcular(BigDecimal pesoKg, BigDecimal tallaCm) {
        BigDecimal tallaM = tallaCm.divide(CM_POR_METRO, DECIMALES_INTERNOS, RoundingMode.HALF_UP);
        BigDecimal valor = pesoKg
                .divide(tallaM.multiply(tallaM), DECIMALES_INTERNOS, RoundingMode.HALF_UP)
                .setScale(DECIMALES_IMC, RoundingMode.HALF_UP);
        return new Imc(valor, ClasificacionImc.de(valor));
    }
}
