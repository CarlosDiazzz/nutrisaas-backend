package mx.nutrisaas.agenda.repository;

import java.time.Instant;

/** Cita pendiente de recordatorio con los datos que necesita el correo. */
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
        String nutriologo) {}
