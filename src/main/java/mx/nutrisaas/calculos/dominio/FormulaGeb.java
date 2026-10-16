package mx.nutrisaas.calculos.dominio;

import java.math.BigDecimal;

/**
 * Ecuación del gasto energético basal (GEB) en kcal/día. Una implementación por fórmula: agregar una nueva es
 * agregar una clase en este paquete, sin tocar las existentes.
 */
public interface FormulaGeb {

    /** Código que se guarda en {@code planes_alimentacion.formula_geb}. */
    String codigo();

    /** Nombre para mostrar. */
    String nombre();

    /**
     * @return GEB sin redondear; se redondea solo al presentar
     */
    BigDecimal calcular(Sexo sexo, BigDecimal pesoKg, BigDecimal tallaCm, int edadAnios);
}
