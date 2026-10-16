package mx.nutrisaas.db;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.util.List;
import mx.nutrisaas.support.PruebaDeIntegracion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@PruebaDeIntegracion
class MigracionesIntegrationTest {

    private final JdbcTemplate jdbc;

    @Autowired
    MigracionesIntegrationTest(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Test
    void flywayDeberiaAplicarLasMigracionesV1V2YLosDatosDeDesarrolloSinErrores() {
        List<String> versiones = jdbc.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success AND version IS NOT NULL ORDER BY installed_rank",
                String.class);

        assertThat(versiones).containsExactly("1", "2", "2.1");
    }

    @Test
    void deberiaSembrarLosCatalogosDeLaMigracionV2() {
        assertThat(contar("subgrupos_alimento")).isEqualTo(17);
        assertThat(contar("grupos_alimento")).isEqualTo(8);
        assertThat(contar("tiempos_comida")).isEqualTo(5);
        assertThat(contar("unidades_medida")).isEqualTo(7);
    }

    @Test
    void enElPerfilTestDeberiaHaberAlMenos30AlimentosDeDesarrolloEnTodosLosSubgrupos() {
        assertThat(contar("alimentos")).isGreaterThanOrEqualTo(30);
        Integer subgruposSinAlimentos = jdbc.queryForObject(
                "SELECT count(*) FROM subgrupos_alimento s WHERE NOT EXISTS (SELECT 1 FROM alimentos a WHERE a.subgrupo_id = s.id)",
                Integer.class);
        assertThat(subgruposSinAlimentos).isZero();
    }

    @Test
    void deberiaIncluirLosAlimentosDeLasPantallasDeDiseno() {
        List<String> nombres = jdbc.queryForList("SELECT nombre FROM alimentos", String.class);

        assertThat(nombres).contains(
                "Tortilla de maíz", "Bolillo sin migajón", "Avena en hojuelas", "Frijoles cocidos", "Manzana",
                "Papaya picada", "Jitomate", "Brócoli cocido", "Pechuga de pollo sin piel", "Atún en agua",
                "Huevo entero", "Queso panela", "Leche descremada", "Aceite vegetal", "Aguacate", "Almendras");
    }

    @Test
    void planesUnVigenteDeberiaRechazarDosPlanesVigentesTraslapadosDelMismoPaciente() {
        jdbc.update("INSERT INTO consultorios (nombre) VALUES ('Consultorio de planes')");
        Long consultorioId = jdbc.queryForObject(
                "SELECT id FROM consultorios WHERE nombre = 'Consultorio de planes'", Long.class);
        Long usuarioId = jdbc.queryForObject(
                "INSERT INTO usuarios (email, password_hash, rol) VALUES ('planes@prueba.mx', 'x', 'NUTRIOLOGO') RETURNING id",
                Long.class);
        jdbc.update("INSERT INTO nutriologos (usuario_id, consultorio_id, nombre, primer_apellido) VALUES (?, ?, 'N', 'P')",
                usuarioId, consultorioId);
        Long pacienteId = jdbc.queryForObject(
                "INSERT INTO pacientes (consultorio_id, nombre, primer_apellido, fecha_nacimiento, sexo) "
                        + "VALUES (?, 'P', 'P', '2000-01-01', 'F') RETURNING id",
                Long.class, consultorioId);

        String insertarPlan = "INSERT INTO planes_alimentacion (consultorio_id, paciente_id, nutriologo_id, nombre, "
                + "formula_geb, factor_actividad, kcal_objetivo, proteina_pct, lipidos_pct, vigente_desde, vigente_hasta) "
                + "VALUES (?, ?, ?, 'Plan', 'MIFFLIN_ST_JEOR', 1.55, 1600, 20, 30, ?::date, ?::date)";
        jdbc.update(insertarPlan, consultorioId, pacienteId, usuarioId, "2030-01-01", "2030-01-31");

        assertThatThrownBy(() -> jdbc.update(insertarPlan, consultorioId, pacienteId, usuarioId, "2030-01-15", null))
                .isInstanceOf(DataIntegrityViolationException.class)
                .rootCause()
                .isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo("23P01"));
        // Un plan que empieza al día siguiente sí es válido: no se traslapa.
        jdbc.update(insertarPlan, consultorioId, pacienteId, usuarioId, "2030-02-01", null);
    }

    private int contar(String tabla) {
        return jdbc.queryForObject("SELECT count(*) FROM " + tabla, Integer.class);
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
