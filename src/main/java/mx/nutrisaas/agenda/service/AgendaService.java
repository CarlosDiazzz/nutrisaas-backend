package mx.nutrisaas.agenda.service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import mx.nutrisaas.agenda.domain.Cita;
import mx.nutrisaas.agenda.dto.CambioDeEstado;
import mx.nutrisaas.agenda.dto.CitaReprogramarRequest;
import mx.nutrisaas.agenda.dto.CitaRequest;
import mx.nutrisaas.agenda.dto.CitaResponse;

public interface AgendaService {

    /**
     * Citas que tocan [desde, hasta). Sin filtros devuelve las del usuario autenticado;
     * con {@code pacienteId} y sin {@code nutriologoId}, las de todos los nutriólogos del consultorio.
     */
    List<CitaResponse> listar(Instant desde, Instant hasta, Long nutriologoId, Long pacienteId);

    /** Valida el empalme con un mensaje claro; la restricción de la base cubre las carreras. */
    CitaResponse crear(CitaRequest solicitud);

    CitaResponse reprogramar(Long id, CitaReprogramarRequest solicitud);

    CitaResponse cambiarEstado(Long id, CambioDeEstado estado);

    /** Marca la cita como atendida al guardar su consulta (misma transacción). */
    void marcarAtendida(Long citaId, Long pacienteId);

    /** Recordatorios enviados en el consultorio durante [desde, hasta). */
    long contarRecordatoriosEnviados(Instant desde, Instant hasta);

    /**
     * La próxima cita del paciente que sigue programada o confirmada y no ha terminado a las {@code ahora}. Opera
     * con el consultorio dado, sin {@code TenantContext}: la usa la app del paciente.
     */
    Optional<Cita> proximaDelPaciente(Long consultorioId, Long pacienteId, Instant ahora);

    /** La cita más reciente del paciente que no se canceló, para saber qué nutriólogo lo atiende. */
    Optional<Cita> ultimaDelPaciente(Long consultorioId, Long pacienteId);
}
