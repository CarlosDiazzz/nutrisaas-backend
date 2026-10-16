package mx.nutrisaas.planes.domain;

/** Estado de un plan. Se calcula con la fecha de hoy del consultorio; no se guarda. */
public enum EstadoPlan {
    PLANTILLA("Plantilla", "neutro"),
    BORRADOR("Borrador", "neutro"),
    PROGRAMADO("Programado", "info"),
    VIGENTE("Vigente", "ok"),
    FINALIZADO("Finalizado", "info");

    private final String etiqueta;
    private final String variante;

    EstadoPlan(String etiqueta, String variante) {
        this.etiqueta = etiqueta;
        this.variante = variante;
    }

    public String etiqueta() {
        return etiqueta;
    }

    /** Variante de la insignia del sistema de diseño. */
    public String variante() {
        return variante;
    }
}
