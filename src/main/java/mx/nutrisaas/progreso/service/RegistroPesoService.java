package mx.nutrisaas.progreso.service;

import java.time.LocalDate;
import mx.nutrisaas.progreso.dto.RegistroRequest;
import mx.nutrisaas.progreso.dto.RegistroResponse;

/** Registros de peso del paciente autenticado. El paciente sale solo del JWT. */
public interface RegistroPesoService {

    /**
     * Crea o actualiza el registro del día. La fecha, en la zona del consultorio, no puede ser futura ni anterior a
     * 90 días (400).
     */
    RegistroResponse guardar(LocalDate fecha, RegistroRequest solicitud);

    /** @throws mx.nutrisaas.shared.exception.RecursoNoEncontradoException si no hay un registro propio ese día */
    void borrar(LocalDate fecha);
}
