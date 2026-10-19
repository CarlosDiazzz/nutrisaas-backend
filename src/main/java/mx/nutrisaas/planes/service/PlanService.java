package mx.nutrisaas.planes.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import mx.nutrisaas.planes.domain.PlanAlimentacion;
import mx.nutrisaas.planes.dto.DistribucionRequest;
import mx.nutrisaas.planes.dto.DistribucionResponse;
import mx.nutrisaas.planes.dto.PlanCrearRequest;
import mx.nutrisaas.planes.dto.PlanRequerimientoRequest;
import mx.nutrisaas.planes.dto.PlanResponse;
import mx.nutrisaas.planes.dto.PlanResumenResponse;

/** Planes de alimentación del consultorio del usuario. Todo plan de otro consultorio responde 404. */
public interface PlanService {

    /**
     * Crea un borrador con el requerimiento calculado con la medición de la consulta (por defecto la más
     * reciente): fórmula Mifflin-St Jeor, factor del nivel de actividad del expediente (1.55 si no tiene),
     * kcal objetivo igual al GET redondeado y proteínas 20 % / lípidos 30 %.
     *
     * <p>Con {@code plantillaId} copia energía, porcentajes, distribución y menú de la plantilla (404 si no lo es).
     */
    PlanResponse crear(Long pacienteId, PlanCrearRequest solicitud);

    List<PlanResumenResponse> listarDelPaciente(Long pacienteId);

    PlanResponse obtener(Long id);

    /** @throws mx.nutrisaas.shared.exception.ConflictoException (409) si el plan ya está activo */
    PlanResponse actualizarRequerimiento(Long id, PlanRequerimientoRequest solicitud);

    DistribucionResponse obtenerDistribucion(Long id);

    /** Reemplaza la cuadrícula completa. @throws mx.nutrisaas.shared.exception.ConflictoException (409) si el plan ya está activo */
    DistribucionResponse reemplazarDistribucion(Long id, DistribucionRequest solicitud);

    /**
     * Activa el plan desde la fecha y, en la misma transacción, cierra el plan que regía (hasta el día anterior).
     * Se reintenta ante deadlocks; la restricción {@code planes_un_vigente} cubre las carreras (409).
     */
    PlanResponse activar(Long id, LocalDate desde);

    /**
     * El plan que rige el día {@code hoy} para el paciente, si lo hay. Opera con el consultorio dado, sin
     * {@code TenantContext}; {@code hoy} ya viene en la zona horaria del consultorio.
     */
    Optional<PlanAlimentacion> vigenteDelPaciente(Long consultorioId, Long pacienteId, LocalDate hoy);
}
