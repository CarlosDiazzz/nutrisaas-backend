package mx.nutrisaas.catalogo.domain;

/** Origen de un alimento del catálogo. Solo {@link #SMAE} es global; el resto pertenece a un consultorio. */
public enum FuenteAlimento {
    SMAE,
    USDA_FDC,
    OPEN_FOOD_FACTS,
    PROPIO;

    /** Los importados siempre traen su identificador en la fuente externa (fdcId o código de barras). */
    public boolean esImportado() {
        return this == USDA_FDC || this == OPEN_FOOD_FACTS;
    }
}
