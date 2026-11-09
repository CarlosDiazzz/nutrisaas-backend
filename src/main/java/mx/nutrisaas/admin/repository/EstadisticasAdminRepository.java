package mx.nutrisaas.admin.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Consultas de agregación del administrador. Son propias de este módulo y devuelven <b>solo conteos</b> y datos del
 * consultorio y de su nutriólogo responsable (nombre y correo, necesarios para cobrar): nunca una fila de paciente,
 * expediente, consulta, plan o registro. Una prueba de arquitectura impide que el módulo dependa de los
 * repositorios clínicos.
 */
@Repository
public class EstadisticasAdminRepository {

    /** Un consultorio con su responsable y sus conteos. {@code estado} es ACTIVO o SUSPENDIDO. */
    public record FilaConsultorio(
            Long id,
            String nombre,
            String telefono,
            String direccion,
            String zonaHoraria,
            String estado,
            LocalDate altaEl,
            String responsable,
            String responsableCorreo,
            long nutriologos,
            long pacientesActivos,
            long pacientesConCuentaMovil) {}

    public record UsoPlataforma(
            long nutriologos, long pacientesActivos, long pacientesConCuentaMovil, long planesVigentes, long citasEstaSemana) {}

    private static final String CONSULTORIOS = """
            SELECT c.id, c.nombre, c.telefono, c.direccion, c.zona_horaria, c.estado,
                   (c.created_at AT TIME ZONE c.zona_horaria)::date AS alta_el,
                   r.nombre || ' ' || r.primer_apellido AS responsable,
                   u.email AS responsable_correo,
                   (SELECT count(*) FROM nutriologos n WHERE n.consultorio_id = c.id) AS nutriologos,
                   (SELECT count(*) FROM pacientes p WHERE p.consultorio_id = c.id AND p.fecha_baja IS NULL) AS pacientes_activos,
                   (SELECT count(*) FROM pacientes p
                     WHERE p.consultorio_id = c.id AND p.fecha_baja IS NULL AND p.usuario_id IS NOT NULL) AS pacientes_con_cuenta_movil
              FROM consultorios c
              LEFT JOIN nutriologos r ON r.consultorio_id = c.id AND r.es_responsable
              LEFT JOIN usuarios u ON u.id = r.usuario_id
            """;

    private static final String USO = """
            SELECT (SELECT count(*) FROM nutriologos) AS nutriologos,
                   (SELECT count(*) FROM pacientes WHERE fecha_baja IS NULL) AS pacientes_activos,
                   (SELECT count(*) FROM pacientes WHERE fecha_baja IS NULL AND usuario_id IS NOT NULL) AS pacientes_con_cuenta_movil,
                   (SELECT count(*) FROM planes_alimentacion
                     WHERE paciente_id IS NOT NULL AND vigente_desde <= :hoy
                       AND (vigente_hasta IS NULL OR vigente_hasta >= :hoy)) AS planes_vigentes,
                   (SELECT count(*) FROM citas
                     WHERE inicio >= :desde AND inicio < :hasta AND estado <> 'CANCELADA') AS citas_esta_semana
            """;

    private final JdbcClient jdbc;

    public EstadisticasAdminRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<FilaConsultorio> consultorios() {
        return jdbc.sql(CONSULTORIOS + " ORDER BY c.nombre").query(FilaConsultorio.class).list();
    }

    public Optional<FilaConsultorio> consultorio(Long id) {
        return jdbc.sql(CONSULTORIOS + " WHERE c.id = :id").param("id", id).query(FilaConsultorio.class).optional();
    }

    /** Totales de la plataforma; la semana va de {@code desde} (inclusive) a {@code hasta} (exclusive). */
    public UsoPlataforma uso(LocalDate hoy, LocalDate desde, LocalDate hasta) {
        return jdbc.sql(USO)
                .param("hoy", hoy)
                .param("desde", desde)
                .param("hasta", hasta)
                .query(UsoPlataforma.class)
                .single();
    }

    /** Planes de alimentación vigentes y citas de la semana de <b>un</b> consultorio (solo los conteos). */
    public record UsoConsultorio(long planesVigentes, long citasEstaSemana) {}

    public UsoConsultorio usoDe(Long consultorioId, LocalDate hoy, LocalDate desde, LocalDate hasta) {
        return jdbc.sql("""
                        SELECT (SELECT count(*) FROM planes_alimentacion
                                 WHERE consultorio_id = :id AND paciente_id IS NOT NULL AND vigente_desde <= :hoy
                                   AND (vigente_hasta IS NULL OR vigente_hasta >= :hoy)) AS planes_vigentes,
                               (SELECT count(*) FROM citas
                                 WHERE consultorio_id = :id AND inicio >= :desde AND inicio < :hasta
                                   AND estado <> 'CANCELADA') AS citas_esta_semana
                        """)
                .param("id", consultorioId)
                .param("hoy", hoy)
                .param("desde", desde)
                .param("hasta", hasta)
                .query(UsoConsultorio.class)
                .single();
    }
}
