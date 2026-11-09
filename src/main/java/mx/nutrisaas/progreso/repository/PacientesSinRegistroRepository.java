package mx.nutrisaas.progreso.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Pacientes a quienes toca recordar su peso. Es una consulta entre varias tablas que solo lee identificadores,
 * por eso va en SQL directo. Debe ejecutarse dentro de una transacción: los bloqueos de fila duran hasta que termina.
 */
@Repository
public class PacientesSinRegistroRepository {

    /** El paciente que se va a avisar: su cuenta y su consultorio. */
    public record Destinatario(Long pacienteId, Long usuarioId, Long consultorioId) {}

    // Todo se evalúa en la zona de cada consultorio: «hoy», el día de la semana y la hora.
    // SKIP LOCKED: si otra instancia ya tomó a un paciente, esta lo salta y no se envía dos veces.
    private static final String SELECCIONAR_Y_BLOQUEAR = """
            SELECT p.id, p.usuario_id, p.consultorio_id
            FROM pacientes p
            JOIN consultorios k ON k.id = p.consultorio_id
            CROSS JOIN LATERAL (SELECT (CAST(:ahora AS timestamptz) AT TIME ZONE k.zona_horaria) AS hora_local) l
            WHERE p.usuario_id IS NOT NULL AND p.fecha_baja IS NULL
              AND date_part('isodow', l.hora_local) = :dia AND date_part('hour', l.hora_local) = :hora
              AND EXISTS (
                SELECT 1 FROM planes_alimentacion pl
                WHERE pl.paciente_id = p.id AND pl.vigente_desde <= l.hora_local::date
                  AND (pl.vigente_hasta IS NULL OR pl.vigente_hasta >= l.hora_local::date))
              AND NOT EXISTS (
                SELECT 1 FROM registros_progreso r
                WHERE r.paciente_id = p.id AND r.fecha > l.hora_local::date - :diasSinRegistro)
              AND NOT EXISTS (
                SELECT 1 FROM notificaciones n
                WHERE n.usuario_id = p.usuario_id AND n.tipo = 'PROGRESO' AND n.created_at > CAST(:ahora AS timestamptz) - interval '6 days')
            ORDER BY p.id
            FOR UPDATE OF p SKIP LOCKED
            """;

    private final JdbcClient jdbc;

    public PacientesSinRegistroRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * @param dia día de la semana de aviso (1 = lunes … 7 = domingo)
     * @param hora hora del día (0 a 23) en la que se avisa
     * @param diasSinRegistro días sin registrar peso a partir de los cuales se avisa: con 7, un registro de hace exactamente
     *     una semana ya cuenta como pendiente y uno de hace seis días todavía no
     */
    public List<Destinatario> bloquearPendientes(Instant ahora, int dia, int hora, int diasSinRegistro) {
        return jdbc.sql(SELECCIONAR_Y_BLOQUEAR)
                .param("ahora", Timestamp.from(ahora))
                .param("dia", dia)
                .param("hora", hora)
                .param("diasSinRegistro", diasSinRegistro)
                .query((rs, n) -> new Destinatario(rs.getLong("id"), rs.getLong("usuario_id"), rs.getLong("consultorio_id")))
                .list();
    }

    /**
     * Si el usuario ya tiene un aviso de progreso de los últimos 6 días. Se vuelve a preguntar con el paciente
     * bloqueado: la selección se hizo con una foto anterior de la base y otra ejecución pudo confirmar su aviso
     * justo antes de que este bloqueo se obtuviera.
     */
    public boolean yaAvisado(Long usuarioId, Instant ahora) {
        return jdbc.sql("""
                        SELECT EXISTS (
                          SELECT 1 FROM notificaciones
                          WHERE usuario_id = :usuarioId AND tipo = 'PROGRESO'
                            AND created_at > CAST(:ahora AS timestamptz) - interval '6 days')""")
                .param("usuarioId", usuarioId)
                .param("ahora", Timestamp.from(ahora))
                .query(Boolean.class)
                .single();
    }
}
