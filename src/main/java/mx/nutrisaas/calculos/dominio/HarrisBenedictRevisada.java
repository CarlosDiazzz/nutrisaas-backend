package mx.nutrisaas.calculos.dominio;

import java.math.BigDecimal;

/** Harris-Benedict revisada (Roza y Shizgal, 1984). */
public final class HarrisBenedictRevisada implements FormulaGeb {

    @Override
    public String codigo() {
        return "HARRIS_BENEDICT_REVISADA";
    }

    @Override
    public String nombre() {
        return "Harris-Benedict revisada (Roza y Shizgal, 1984)";
    }

    @Override
    public BigDecimal calcular(Sexo sexo, BigDecimal pesoKg, BigDecimal tallaCm, int edadAnios) {
        BigDecimal edad = BigDecimal.valueOf(edadAnios);
        return sexo == Sexo.MUJER
                ? new BigDecimal("447.593").add(new BigDecimal("9.247").multiply(pesoKg)).add(new BigDecimal("3.098").multiply(tallaCm)).subtract(new BigDecimal("4.330").multiply(edad))
                : new BigDecimal("88.362").add(new BigDecimal("13.397").multiply(pesoKg)).add(new BigDecimal("4.799").multiply(tallaCm)).subtract(new BigDecimal("5.677").multiply(edad));
    }
}
