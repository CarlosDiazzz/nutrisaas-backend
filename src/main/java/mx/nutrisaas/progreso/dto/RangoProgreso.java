package mx.nutrisaas.progreso.dto;

/** Rango de la gráfica de progreso, contado hacia atrás desde «hoy» en la zona del consultorio. */
public enum RangoProgreso {
    MES(1),
    TRIMESTRE(3),
    TODO(0);

    private final int meses;

    RangoProgreso(int meses) {
        this.meses = meses;
    }

    /** Meses hacia atrás desde hoy; 0 en {@code TODO}, que no recorta. */
    public int meses() {
        return meses;
    }
}
