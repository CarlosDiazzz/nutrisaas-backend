package mx.nutrisaas.calculos.dominio;

import java.math.BigDecimal;

/**
 * Índice de masa corporal. No se almacena: se calcula con el peso y la talla de la medición.
 *
 * @param valor IMC con un decimal
 * @param clasificacion categoría de la OMS
 */
public record Imc(BigDecimal valor, ClasificacionImc clasificacion) {}
