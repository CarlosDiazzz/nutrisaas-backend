package mx.nutrisaas.calculos.dominio;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Resuelve las fórmulas del GEB por su código. Recibe todas las implementaciones disponibles. */
public final class CatalogoFormulasGeb {

    private final Map<String, FormulaGeb> porCodigo = new LinkedHashMap<>();

    public CatalogoFormulasGeb(List<FormulaGeb> formulas) {
        formulas.forEach(formula -> porCodigo.put(formula.codigo(), formula));
    }

    /** @throws CalculoInvalidoException si el código no corresponde a ninguna fórmula */
    public FormulaGeb porCodigo(String codigo) {
        FormulaGeb formula = porCodigo.get(codigo);
        if (formula == null) {
            throw new CalculoInvalidoException("Fórmula del GEB desconocida: " + codigo);
        }
        return formula;
    }

    /** Todas las fórmulas, en el orden en que se registraron. */
    public List<FormulaGeb> todas() {
        return List.copyOf(porCodigo.values());
    }
}
