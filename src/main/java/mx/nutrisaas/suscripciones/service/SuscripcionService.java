package mx.nutrisaas.suscripciones.service;

import java.util.List;
import mx.nutrisaas.consultorio.domain.Consultorio;
import mx.nutrisaas.suscripciones.dto.PlanSuscripcionResponse;
import mx.nutrisaas.suscripciones.dto.SolicitudCambioPlanRequest;
import mx.nutrisaas.suscripciones.dto.SuscripcionResponse;

/** Suscripción del consultorio del usuario autenticado. */
public interface SuscripcionService {

    /** Prueba gratuita del plan Profesional que recibe un consultorio recién registrado (en la transacción del registro). */
    void iniciarPrueba(Consultorio consultorio);

    SuscripcionResponse obtenerActual();

    /** Planes activos, con el del periodo vigente marcado. */
    List<PlanSuscripcionResponse> listarPlanes();

    /** Avisa al administrador por correo y lo deja en la bitácora. El cambio lo aplica el administrador. */
    void solicitarCambioDePlan(SolicitudCambioPlanRequest solicitud);
}
