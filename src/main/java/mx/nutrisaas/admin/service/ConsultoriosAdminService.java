package mx.nutrisaas.admin.service;

import java.util.List;
import mx.nutrisaas.admin.dto.CambioPlanRequest;
import mx.nutrisaas.admin.dto.ConsultorioAdminDetalle;
import mx.nutrisaas.admin.dto.ConsultorioAdminResumen;
import mx.nutrisaas.admin.dto.PeriodoAdminResponse;
import mx.nutrisaas.admin.dto.RegistrarPagoRequest;
import mx.nutrisaas.admin.dto.SuspenderRequest;
import mx.nutrisaas.shared.dto.PaginaResponse;
import mx.nutrisaas.suscripciones.domain.SituacionSuscripcion;

/** Lo que el administrador ve y hace con cada consultorio. Nunca toca datos de pacientes. */
public interface ConsultoriosAdminService {

    /** Lista paginada. {@code texto} busca en el nombre del consultorio y en el nombre o correo de su responsable. */
    PaginaResponse<ConsultorioAdminResumen> listar(String texto, SituacionSuscripcion situacion, Short planId, int pagina, int tamano);

    ConsultorioAdminDetalle detalle(Long consultorioId);

    List<PeriodoAdminResponse> periodos(Long consultorioId);

    PeriodoAdminResponse registrarPago(Long consultorioId, RegistrarPagoRequest solicitud);

    ConsultorioAdminDetalle cambiarPlan(Long consultorioId, CambioPlanRequest solicitud);

    /** Suspende el consultorio, revoca las sesiones de su personal y deja el motivo en la bitácora. No borra nada. */
    ConsultorioAdminDetalle suspender(Long consultorioId, SuspenderRequest solicitud);

    ConsultorioAdminDetalle reactivar(Long consultorioId);
}
