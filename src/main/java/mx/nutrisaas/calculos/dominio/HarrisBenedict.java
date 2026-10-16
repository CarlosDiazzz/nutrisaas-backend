package mx.nutrisaas.calculos.dominio;

import java.math.BigDecimal;

/** Harris-Benedict (1918). */
public final class HarrisBenedict implements FormulaGeb {

    @Override
    public String codigo() {
        return "HARRIS_BENEDICT";
    }

    @Override
    public String nombre() {
        return "Harris-Benedict (1918)";
    }

    @Override
    public BigDecimal calcular(Sexo sexo, BigDecimal pesoKg, BigDecimal tallaCm, int edadAnios) {
        BigDecimal edad = BigDecimal.valueOf(edadAnios);
        return sexo == Sexo.MUJER
                ? new BigDecimal("655.0955").add(new BigDecimal("9.5634").multiply(pesoKg)).add(new BigDecimal("1.8496").multiply(tallaCm)).subtract(new BigDecimal("4.6756").multiply(edad))
                : new BigDecimal("66.4730").add(new BigDecimal("13.7516").multiply(pesoKg)).add(new BigDecimal("5.0033").multiply(tallaCm)).subtract(new BigDecimal("6.7550").multiply(edad));
    }
}
