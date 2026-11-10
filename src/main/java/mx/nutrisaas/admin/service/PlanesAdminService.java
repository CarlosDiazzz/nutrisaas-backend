package mx.nutrisaas.admin.service;

import java.util.List;
import mx.nutrisaas.admin.dto.PlanAdminRequest;
import mx.nutrisaas.admin.dto.PlanAdminResponse;

public interface PlanesAdminService {

    List<PlanAdminResponse> listar();

    PlanAdminResponse crear(PlanAdminRequest solicitud);

    /** Cambiar el precio no afecta a los periodos ya creados. No se puede desactivar el último plan activo. */
    PlanAdminResponse editar(Short id, PlanAdminRequest solicitud);
}
