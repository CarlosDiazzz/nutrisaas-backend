package mx.nutrisaas.admin.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Lectura de la bitácora de administración: las acciones {@code ADMIN_*} y las solicitudes de cambio de plan. */
@Repository
public class BitacoraAdminRepository {

    public record Fila(
            OffsetDateTime ocurridoEn,
            String accion,
            Long consultorioId,
            String consultorio,
            String administrador,
            String detalle,
            String resultado) {}

    private static final String FILTRO = "(b.accion LIKE 'ADMIN\\_%' ESCAPE '\\' OR b.accion = 'SOLICITUD_CAMBIO_PLAN')";

    private final JdbcClient jdbc;

    public BitacoraAdminRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Fila> pagina(int pagina, int tamano) {
        return jdbc.sql("""
                        SELECT b.ocurrido_en, b.accion, b.consultorio_id, c.nombre AS consultorio,
                               a.nombre || ' ' || a.primer_apellido AS administrador, b.detalle, b.resultado
                          FROM bitacora_accesos b
                          LEFT JOIN consultorios c ON c.id = b.consultorio_id
                          LEFT JOIN administradores a ON a.usuario_id = b.usuario_id
                         WHERE %s
                         ORDER BY b.ocurrido_en DESC, b.id DESC
                         LIMIT :limite OFFSET :desde
                        """.formatted(FILTRO))
                .param("limite", tamano)
                .param("desde", (long) pagina * tamano)
                .query(Fila.class)
                .list();
    }

    public long total() {
        return jdbc.sql("SELECT count(*) FROM bitacora_accesos b WHERE " + FILTRO).query(Long.class).single();
    }

    /** Por qué se suspendió el consultorio la última vez. */
    public Optional<String> ultimoMotivoDeSuspension(Long consultorioId) {
        return jdbc.sql("""
                        SELECT detalle FROM bitacora_accesos
                         WHERE accion = 'ADMIN_SUSPENDER' AND consultorio_id = :id AND detalle IS NOT NULL
                         ORDER BY ocurrido_en DESC, id DESC LIMIT 1
                        """)
                .param("id", consultorioId)
                .query(String.class)
                .optional();
    }
}
