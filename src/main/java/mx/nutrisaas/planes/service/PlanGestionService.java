package mx.nutrisaas.planes.service;

import mx.nutrisaas.planes.domain.TipoPlan;
import mx.nutrisaas.planes.dto.DuplicarPlanRequest;
import mx.nutrisaas.planes.dto.PlanListadoResponse;
import mx.nutrisaas.planes.dto.PlanResponse;
import mx.nutrisaas.shared.dto.PaginaResponse;

/** Listado, plantillas, duplicado y borrado de planes del consultorio. */
public interface PlanGestionService {

    /** Plantillas o planes de pacientes del consultorio, con búsqueda por nombre. Página desde 0. */
    PaginaResponse<PlanListadoResponse> listar(TipoPlan tipo, String texto, int pagina, int tamano);

    /** Plantilla vacía con valores iniciales (2,000 kcal, proteínas 20 %, lípidos 30 %); su autor es el usuario. */
    PlanResponse crearPlantilla(String nombre);

    /** Copia un plan como plantilla o como borrador de un paciente. */
    PlanResponse duplicar(Long id, DuplicarPlanRequest solicitud);

    /**
     * Elimina una plantilla (solo su autor; los demás reciben 403) o un borrador. Un plan activado, programado o
     * finalizado responde 409: nada clínico se borra.
     */
    void eliminar(Long id);
}
