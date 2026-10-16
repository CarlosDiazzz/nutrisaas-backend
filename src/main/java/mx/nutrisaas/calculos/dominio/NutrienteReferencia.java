package mx.nutrisaas.calculos.dominio;

/** Nutriente con el que se calcula el equivalente de un grupo de alimentos del SMAE. */
public enum NutrienteReferencia {
    ENERGIA("energía"),
    PROTEINA("proteínas"),
    LIPIDOS("lípidos"),
    HIDRATOS("hidratos de carbono");

    private final String etiqueta;

    NutrienteReferencia(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
