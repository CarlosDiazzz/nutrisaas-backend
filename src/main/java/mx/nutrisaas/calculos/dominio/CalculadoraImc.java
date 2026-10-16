package mx.nutrisaas.calculos.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** IMC = peso ÷ (talla en m)², clasificado con los límites de la OMS para adultos. */
public final class CalculadoraImc {

    private static final BigDecimal CM_POR_METRO = new BigDecimal("100");
    private static final int DECIMALES_INTERNOS = 6;
    private static final int DECIMALES_IMC = 1;

    private CalculadoraImc() {}

    /** IMC redondeado a un decimal (el valor que ve el nutriólogo). */
    public static BigDecimal imc(BigDecimal pesoKg, BigDecimal tallaCm) {
        BigDecimal tallaM = tallaCm.divide(CM_POR_METRO, DECIMALES_INTERNOS, RoundingMode.HALF_UP);
        return pesoKg
                .divide(tallaM.multiply(tallaM), DECIMALES_INTERNOS, RoundingMode.HALF_UP)
                .setScale(DECIMALES_IMC, RoundingMode.HALF_UP);
    }

    public static ClasificacionImc clasificar(BigDecimal imc) {
        return ClasificacionImc.de(imc);
    }

    /** El IMC con su clasificación; se clasifica el valor ya redondeado, como se muestra. */
    public static Imc calcular(BigDecimal pesoKg, BigDecimal tallaCm) {
        BigDecimal valor = imc(pesoKg, tallaCm);
        return new Imc(valor, clasificar(valor));
    }
}
