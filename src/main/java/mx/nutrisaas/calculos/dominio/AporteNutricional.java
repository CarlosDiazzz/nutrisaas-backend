package mx.nutrisaas.calculos.dominio;

import java.math.BigDecimal;

/**
 * Energía y macronutrientes. Cualquier valor puede faltar (una fuente externa no siempre los publica).
 *
 * @param energiaKcal energía en kcal
 * @param proteinaG proteínas en gramos
 * @param lipidosG lípidos en gramos
 * @param hidratosG hidratos de carbono en gramos
 */
public record AporteNutricional(
        BigDecimal energiaKcal, BigDecimal proteinaG, BigDecimal lipidosG, BigDecimal hidratosG) {

    public BigDecimal de(NutrienteReferencia nutriente) {
        return switch (nutriente) {
            case ENERGIA -> energiaKcal;
            case PROTEINA -> proteinaG;
            case LIPIDOS -> lipidosG;
            case HIDRATOS -> hidratosG;
        };
    }
}
