package mx.nutrisaas.calculos.dominio;

import java.math.BigDecimal;

/** Mifflin-St Jeor (1990). */
public final class MifflinStJeor implements FormulaGeb {

    private static final BigDecimal POR_KG = BigDecimal.TEN;
    private static final BigDecimal POR_CM = new BigDecimal("6.25");
    private static final BigDecimal POR_ANIO = BigDecimal.valueOf(5);
    private static final BigDecimal AJUSTE_MUJER = BigDecimal.valueOf(-161);
    private static final BigDecimal AJUSTE_HOMBRE = BigDecimal.valueOf(5);

    @Override
    public String codigo() {
        return "MIFFLIN_ST_JEOR";
    }

    @Override
    public String nombre() {
        return "Mifflin-St Jeor (1990)";
    }

    @Override
    public BigDecimal calcular(Sexo sexo, BigDecimal pesoKg, BigDecimal tallaCm, int edadAnios) {
        BigDecimal base = POR_KG.multiply(pesoKg)
                .add(POR_CM.multiply(tallaCm))
                .subtract(POR_ANIO.multiply(BigDecimal.valueOf(edadAnios)));
        return base.add(sexo == Sexo.MUJER ? AJUSTE_MUJER : AJUSTE_HOMBRE);
    }
}
