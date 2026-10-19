package mx.nutrisaas.agenda.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Citas por recordar. Es una consulta entre varias tablas que solo lee los datos del correo,
 * por eso va en SQL directo. Debe ejecutarse dentro de una transacción: los bloqueos de fila
 * duran hasta que termina.
 */
@Repository
public class RecordatorioRepository {

    // SKIP LOCKED: si otra instancia ya tomó una cita, esta la salta y no se envía dos veces.
    private static final String SELECCIONAR_Y_BLOQUEAR = """
            SELECT c.id, c.inicio, c.fin, p.nombre AS paciente_nombre, p.email_contacto, p.usuario_id AS paciente_usuario_id,
                   k.nombre AS consultorio, k.zona_horaria, k.telefono, k.direccion,
                   concat_ws(' ', n.nombre, n.primer_apellido, n.segundo_apellido) AS nutriologo
            FROM citas c
            JOIN pacientes p ON p.id = c.paciente_id AND p.consultorio_id = c.consultorio_id
            JOIN consultorios k ON k.id = c.consultorio_id
            JOIN nutriologos n ON n.usuario_id = c.nutriologo_id
            WHERE c.estado IN ('PROGRAMADA', 'CONFIRMADA')
              AND c.recordatorio_enviado_en IS NULL
              AND c.inicio > :ahora AND c.inicio <= :limite
              AND (p.email_contacto IS NOT NULL OR p.usuario_id IS NOT NULL) AND p.fecha_baja IS NULL
            ORDER BY c.inicio
            LIMIT :lote
            FOR UPDATE OF c SKIP LOCKED
            """;

    private final JdbcClient jdbc;

    public RecordatorioRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<CitaPorRecordar> bloquearPendientes(Instant ahora, Instant limite, int lote) {
        return jdbc.sql(SELECCIONAR_Y_BLOQUEAR)
                .param("ahora", Timestamp.from(ahora))
                .param("limite", Timestamp.from(limite))
                .param("lote", lote)
                .query((rs, n) -> new CitaPorRecordar(
                        rs.getLong("id"),
                        rs.getTimestamp("inicio").toInstant(),
                        rs.getTimestamp("fin").toInstant(),
                        rs.getString("paciente_nombre"),
                        rs.getString("email_contacto"),
                        rs.getString("consultorio"),
                        rs.getString("zona_horaria"),
                        rs.getString("telefono"),
                        rs.getString("direccion"),
                        rs.getString("nutriologo"),
                        (Long) rs.getObject("paciente_usuario_id")))
                .list();
    }

    public void marcarEnviado(Long citaId, Instant ahora) {
        jdbc.sql("UPDATE citas SET recordatorio_enviado_en = :ahora WHERE id = :id")
                .param("ahora", Timestamp.from(ahora))
                .param("id", citaId)
                .update();
    }
}
