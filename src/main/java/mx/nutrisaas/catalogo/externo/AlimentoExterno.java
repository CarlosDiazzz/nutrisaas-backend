package mx.nutrisaas.catalogo.externo;

import java.math.BigDecimal;
import mx.nutrisaas.catalogo.domain.FuenteAlimento;

/**
 * Alimento tal como lo publica una fuente externa, con nutrientes por 100 g. Es el formato común de todas las
 * fuentes: agregar una nueva solo exige un adaptador que produzca este registro.
 *
 * @param fuente origen del alimento
 * @param idExterno fdcId de USDA o código de barras de Open Food Facts
 * @param nombre nombre original (USDA viene en inglés)
 * @param marca marca o fabricante, si la hay
 * @param energiaKcal100g energía por 100 g (nula si la fuente no la publica ni se puede calcular)
 * @param proteinaG100g proteínas por 100 g
 * @param lipidosG100g lípidos por 100 g
 * @param hidratosG100g hidratos de carbono por 100 g
 */
public record AlimentoExterno(
        FuenteAlimento fuente,
        String idExterno,
        String nombre,
        String marca,
        BigDecimal energiaKcal100g,
        BigDecimal proteinaG100g,
        BigDecimal lipidosG100g,
        BigDecimal hidratosG100g) {}
