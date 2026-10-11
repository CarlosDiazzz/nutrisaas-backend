package mx.nutrisaas.paciente.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Listado y búsqueda de pacientes de un consultorio.
 *
 * <p>La condición de nombre repite exactamente la expresión del índice {@code ix_pacientes_nombre_trgm}
 * (análisis de normalización, sección 7.1), de modo que PostgreSQL pueda usar el índice trigram.
 * Es SQL directo porque necesita la fecha de la última consulta, que es un dato derivado.
 */
@Repository
public class PacienteBusqueda {

    private static final String CONDICIONES = """
            FROM pacientes p
            WHERE p.consultorio_id = :consultorioId
              AND ((:conBaja AND p.fecha_baja IS NOT NULL) OR (NOT :conBaja AND p.fecha_baja IS NULL))
              AND lower(p.nombre || ' ' || p.primer_apellido || ' ' || coalesce(p.segundo_apellido, ''))
                  LIKE :patron ESCAPE '\\'
            """;

    private static final String SELECCION = """
            SELECT p.id, p.nombre, p.primer_apellido, p.segundo_apellido, p.fecha_nacimiento, p.sexo,
                   p.telefono, p.fecha_baja,
                   (SELECT max(c.fecha) FROM consultas c WHERE c.paciente_id = p.id) AS ultima_consulta
            """;

    private final JdbcClient jdbc;

    public PacienteBusqueda(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * @param texto texto a buscar en nombre y apellidos; vacío para listar todos
     * @param dadosDeBaja {@code true} lista solo los dados de baja; {@code false}, solo los activos
     */
    public Page<PacienteListado> buscar(Long consultorioId, String texto, boolean dadosDeBaja, Pageable pagina) {
        String patron = "%" + escaparComodines(texto.trim().toLowerCase(Locale.ROOT)) + "%";

        long total = jdbc.sql("SELECT count(*) " + CONDICIONES)
                .param("consultorioId", consultorioId)
                .param("conBaja", dadosDeBaja)
                .param("patron", patron)
                .query(Long.class)
                .single();

        List<PacienteListado> filas = jdbc.sql(SELECCION + CONDICIONES + """
                        ORDER BY p.primer_apellido, p.nombre, p.id
                        LIMIT :limite OFFSET :desplazamiento
                        """)
                .param("consultorioId", consultorioId)
                .param("conBaja", dadosDeBaja)
                .param("patron", patron)
                .param("limite", pagina.getPageSize())
                .param("desplazamiento", pagina.getOffset())
                .query((rs, n) -> new PacienteListado(
                        rs.getLong("id"),
                        rs.getString("nombre"),
                        rs.getString("primer_apellido"),
                        rs.getString("segundo_apellido"),
                        rs.getObject("fecha_nacimiento", java.time.LocalDate.class),
                        rs.getString("sexo"),
                        rs.getString("telefono"),
                        aInstant(rs.getTimestamp("fecha_baja")),
                        aInstant(rs.getTimestamp("ultima_consulta"))))
                .list();
        return new PageImpl<>(filas, pagina, total);
    }

    // % y _ son comodines de LIKE: se escapan para que el usuario los busque como texto.
    private static String escaparComodines(String texto) {
        return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static Instant aInstant(Timestamp marca) {
        return marca == null ? null : marca.toInstant();
    }
}
