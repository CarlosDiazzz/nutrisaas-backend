package mx.nutrisaas.calculos.dominio;

import java.math.BigDecimal;

/**
 * Qué aporta una porción en gramos y cuánto se aleja del promedio del subgrupo.
 *
 * @param aporte lo que aporta la porción (puede traer valores nulos si la fuente no los publica)
 * @param desviacionEnergiaPct (energía real − energía del subgrupo) ÷ energía del subgrupo × 100; nula si no se puede calcular
 * @param seAlejaDelPromedio {@code true} si la desviación de energía supera ±25 %
 */
public record ResultadoPorcion(AporteNutricional aporte, BigDecimal desviacionEnergiaPct, boolean seAlejaDelPromedio) {}
