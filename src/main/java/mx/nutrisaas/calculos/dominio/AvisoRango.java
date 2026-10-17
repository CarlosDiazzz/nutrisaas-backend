package mx.nutrisaas.calculos.dominio;

import java.math.BigDecimal;

/**
 * Aviso (no error) de que un macronutriente queda fuera del rango de referencia.
 *
 * @param macronutriente el macronutriente fuera de rango
 * @param porcentaje porcentaje de las kcal que aporta
 * @param porDebajo {@code true} si queda por debajo del mínimo; {@code false} si supera el máximo
 */
public record AvisoRango(Macronutriente macronutriente, BigDecimal porcentaje, boolean porDebajo) {

    public String mensaje() {
        BigDecimal limite = porDebajo ? macronutriente.minimoPct() : macronutriente.maximoPct();
        return "%s: %s %% está %s del rango de referencia (%s–%s %%)."
                .formatted(
                        macronutriente.etiqueta(),
                        porcentaje.stripTrailingZeros().toPlainString(),
                        porDebajo ? "por debajo" : "por encima",
                        macronutriente.minimoPct(),
                        macronutriente.maximoPct());
    }
}
