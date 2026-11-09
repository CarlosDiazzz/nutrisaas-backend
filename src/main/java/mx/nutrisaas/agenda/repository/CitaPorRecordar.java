package mx.nutrisaas.agenda.repository;

import java.time.Instant;

/** Cita pendiente de recordatorio con los datos del correo y de la notificación; {@code pacienteUsuarioId} es nulo sin cuenta móvil. */
public record CitaPorRecordar(
        Long id,
        Instant inicio,
        Instant fin,
        String pacienteNombre,
        String emailContacto,
        String consultorio,
        String zonaHoraria,
        String telefono,
        String direccion,
        String nutriologo,
        Long pacienteUsuarioId) {}
