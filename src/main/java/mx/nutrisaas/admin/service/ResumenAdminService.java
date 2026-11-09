package mx.nutrisaas.admin.service;

import java.util.List;
import mx.nutrisaas.admin.dto.PuntoMesResponse;
import mx.nutrisaas.admin.dto.ResumenAdminResponse;

public interface ResumenAdminService {

    ResumenAdminResponse resumen();

    /** Consultorios con un periodo vigente al cierre de cada uno de los últimos {@code meses} meses. */
    List<PuntoMesResponse> consultoriosPorMes(int meses);
}
