package mx.nutrisaas.planes.service;

/** PDF del plan de alimentación para entregar al paciente. */
public interface PlanPdfService {

    /**
     * @param contenido bytes del PDF
     * @param nombreArchivo {@code plan-<apellido>-<aaaa-mm-dd>.pdf}, sin acentos
     */
    record Descarga(byte[] contenido, String nombreArchivo) {}

    /**
     * Genera el PDF con las cantidades ya multiplicadas, las fechas en español y en la zona horaria del consultorio, y
     * registra {@code DESCARGAR_PLAN_PDF} en la bitácora. Un plan de otro consultorio responde 404.
     */
    Descarga generar(Long planId);
}
