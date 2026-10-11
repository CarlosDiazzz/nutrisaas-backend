package mx.nutrisaas.consultorio.service;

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

    ConsultorioResponse obtenerActual();

    ConsultorioResponse actualizar(ConsultorioRequest solicitud);

    List<HorarioResponse> listarHorarios();

    /** Reemplaza todos los bloques de atención en una transacción. */
    List<HorarioResponse> reemplazarHorarios(List<HorarioRequest> bloques);
}
