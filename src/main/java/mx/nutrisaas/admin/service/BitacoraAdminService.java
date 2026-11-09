package mx.nutrisaas.admin.service;

import mx.nutrisaas.admin.dto.BitacoraAdminResponse;
import mx.nutrisaas.shared.dto.PaginaResponse;

/** Las acciones de administración (ADMIN_*) y las solicitudes de cambio de plan, de la más reciente a la más antigua. */
public interface BitacoraAdminService {

    PaginaResponse<BitacoraAdminResponse> listar(int pagina, int tamano);
}
