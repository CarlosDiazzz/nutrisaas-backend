package mx.nutrisaas.planes.pdf;

import java.util.List;

/**
 * Todo lo que lleva el PDF del plan, ya formateado para mostrarse: el generador solo lo maqueta.
 *
 * @param paciente nombre del paciente; nulo en una plantilla
 * @param tiempos encabezados cortos de la tabla (Desayuno, Col. mat., …)
 * @param dias días del menú que tienen alimentos (los vacíos se omiten)
 */
public record PlanPdfModelo(
        String consultorio,
        String nutriologo,
        String cedula,
        String fecha,
        String paciente,
        String nombrePlan,
        String energia,
        List<String> tiempos,
        List<FilaEquivalentes> filas,
        List<DiaMenu> dias,
        String notaIntercambio) {

    /** Una fila de la tabla de equivalentes: subgrupo, una celda por tiempo y el total. */
    public record FilaEquivalentes(String subgrupo, List<String> celdas, String total) {}

    public record DiaMenu(String nombre, List<TiempoMenu> tiempos) {}

    public record TiempoMenu(String nombre, String alimentos) {}
}
