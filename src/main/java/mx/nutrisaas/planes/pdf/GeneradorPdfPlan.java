package mx.nutrisaas.planes.pdf;

/**
 * Convierte el modelo del plan en un PDF. Es una interfaz para poder cambiar la biblioteca de PDF sin tocar el
 * servicio que arma los datos (inversión de dependencias).
 */
public interface GeneradorPdfPlan {

    /** @return los bytes de un PDF tamaño carta con márgenes de 2 cm */
    byte[] generar(PlanPdfModelo modelo);
}
