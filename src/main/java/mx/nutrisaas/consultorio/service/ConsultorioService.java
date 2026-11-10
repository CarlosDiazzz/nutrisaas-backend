package mx.nutrisaas.consultorio.service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import mx.nutrisaas.consultorio.domain.Consultorio;
import mx.nutrisaas.consultorio.dto.ConsultorioRequest;
import mx.nutrisaas.consultorio.dto.ConsultorioResponse;
import mx.nutrisaas.consultorio.dto.HorarioRequest;
import mx.nutrisaas.consultorio.dto.HorarioResponse;

public interface ConsultorioService {

    /** Crea un consultorio nuevo (solo para el registro). */
    Consultorio crear(String nombre);

    /** Consultorio por id, para armar la sesión de un usuario ya identificado. */
    Consultorio obtener(Long consultorioId);

    /**
     * Consultorio bloqueado con {@code SELECT … FOR UPDATE} hasta que termine la transacción en curso: serializa las
     * operaciones que comparten un límite del consultorio (como el máximo de pacientes del plan).
     */
    Consultorio bloquear(Long consultorioId);

    /** Suspende el consultorio (el motivo y quién lo hizo van en la bitácora, no aquí). No borra nada. */
    void suspender(Long consultorioId);

    void reactivar(Long consultorioId);

    /** Todos los consultorios, para las tareas programadas que revisan cada uno en su zona horaria. */
    List<Consultorio> listarTodos();

    ConsultorioResponse obtenerActual();

    /** Zona horaria del consultorio del usuario autenticado. */
    ZoneId zonaHorariaActual();

    /** La fecha de hoy en la zona horaria del consultorio del usuario autenticado. */
    LocalDate hoy();

    ConsultorioResponse actualizar(ConsultorioRequest solicitud);

    List<HorarioResponse> listarHorarios();

    /** Reemplaza todos los bloques de atención en una transacción. */
    List<HorarioResponse> reemplazarHorarios(List<HorarioRequest> bloques);
}
