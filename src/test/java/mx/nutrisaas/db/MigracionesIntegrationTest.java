package mx.nutrisaas.db;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class MigracionesIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:18");

    private final JdbcTemplate jdbc;

    @Autowired
    MigracionesIntegrationTest(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Test
    void flywayDeberiaAplicarLaMigracionV1SinErrores() {
        List<String> versiones = jdbc.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success ORDER BY installed_rank", String.class);

        assertThat(versiones).containsExactly("1");
    }

    @Test
    void deberiaTenerLasExtensionesBtreeGistYPgTrgm() {
        List<String> extensiones = jdbc.queryForList(
                "SELECT extname FROM pg_extension WHERE extname IN ('btree_gist', 'pg_trgm')", String.class);

        assertThat(extensiones).containsExactlyInAnyOrder("btree_gist", "pg_trgm");
    }

    @Test
    void citasSinEmpalmeDeberiaRechazarCitasEmpalmadasDelMismoNutriologo() {
        jdbc.update("INSERT INTO consultorios (nombre) VALUES ('Consultorio de prueba')");
        Long consultorioId = jdbc.queryForObject(
                "SELECT id FROM consultorios WHERE nombre = 'Consultorio de prueba'", Long.class);
        Long usuarioId = jdbc.queryForObject(
                "INSERT INTO usuarios (email, password_hash, rol) VALUES ('nutriologo@prueba.mx', 'x', 'NUTRIOLOGO') RETURNING id",
                Long.class);
        jdbc.update("INSERT INTO nutriologos (usuario_id, consultorio_id, nombre, primer_apellido) VALUES (?, ?, 'N', 'P')",
                usuarioId, consultorioId);
        Long pacienteId = jdbc.queryForObject(
                "INSERT INTO pacientes (consultorio_id, nombre, primer_apellido, fecha_nacimiento, sexo) "
                        + "VALUES (?, 'P', 'P', '2000-01-01', 'F') RETURNING id",
                Long.class, consultorioId);

        String insertarCita = "INSERT INTO citas (consultorio_id, paciente_id, nutriologo_id, inicio, fin) "
                + "VALUES (?, ?, ?, ?::timestamptz, ?::timestamptz)";
        jdbc.update(insertarCita, consultorioId, pacienteId, usuarioId, "2030-01-07 16:00Z", "2030-01-07 16:45Z");

        assertThatThrownBy(() -> jdbc.update(insertarCita, consultorioId, pacienteId, usuarioId,
                "2030-01-07 16:15Z", "2030-01-07 17:00Z"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .rootCause()
                .isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo("23P01"));
    }
}
