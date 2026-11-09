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
    void flywayDeberiaAplicarLasMigracionesV1AV3_1YLosDatosDeDesarrolloSinErrores() {
        List<String> versiones = jdbc.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success AND version IS NOT NULL ORDER BY installed_rank",
                String.class);

        assertThat(versiones).containsExactly("1", "2", "2.1", "2.2", "2.3", "3", "3.1");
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

    @Test
    void losAlimentosDeDesarrolloDeberianCumplirLasReglasDeV2_2() {
        // Los de V2_1 existían antes de V2_2: quedan como SMAE y globales (el contenedor lo comparten otras pruebas).
        Integer incumplen = jdbc.queryForObject(
                "SELECT count(*) FROM alimentos WHERE nombre IN ('Tortilla de maíz', 'Manzana', 'Huevo entero', 'Aceite vegetal') "
                        + "AND (fuente <> 'SMAE' OR consultorio_id IS NOT NULL)",
                Integer.class);
        Integer presentes = jdbc.queryForObject(
                "SELECT count(*) FROM alimentos WHERE nombre IN ('Tortilla de maíz', 'Manzana', 'Huevo entero', 'Aceite vegetal')",
                Integer.class);

        assertThat(presentes).isEqualTo(4);
        assertThat(incumplen).isZero();
    }

    private long crearConsultorio(String nombre) {
        return jdbc.queryForObject("INSERT INTO consultorios (nombre) VALUES (?) RETURNING id", Long.class, nombre);
    }

    private void insertarAlimento(Long consultorioId, String fuente, String fuenteId, String nombre) {
        jdbc.update(
                "INSERT INTO alimentos (subgrupo_id, nombre, cantidad, unidad_id, consultorio_id, fuente, fuente_id) "
                        + "SELECT s.id, ?, 1, u.id, ?, ?, ? FROM subgrupos_alimento s, unidades_medida u "
                        + "WHERE s.nombre = 'Frutas' AND u.nombre = 'pieza'",
                nombre, consultorioId, fuente, fuenteId);
    }

    private static String sqlState(Throwable error) {
        return ((SQLException) ((DataIntegrityViolationException) error).getRootCause()).getSQLState();
    }

    @Test
    void soloElSmaePuedeSerGlobalYTodoLoDemasDebePertenecerAUnConsultorio() {
        long consultorio = crearConsultorio("Consultorio de reglas 1");

        assertThatThrownBy(() -> insertarAlimento(null, "PROPIO", null, "Propio sin consultorio"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(e -> assertThat(sqlState(e)).isEqualTo("23514"));
        assertThatThrownBy(() -> insertarAlimento(consultorio, "SMAE", null, "SMAE de un consultorio"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(e -> assertThat(sqlState(e)).isEqualTo("23514"));
        insertarAlimento(consultorio, "PROPIO", null, "Propio válido");
    }

    @Test
    void unAlimentoImportadoDebeTraerSuIdentificadorExterno() {
        long consultorio = crearConsultorio("Consultorio de reglas 2");

        assertThatThrownBy(() -> insertarAlimento(consultorio, "USDA_FDC", null, "USDA sin id"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(e -> assertThat(sqlState(e)).isEqualTo("23514"));
        insertarAlimento(consultorio, "USDA_FDC", "1750339", "USDA con id");
    }

    @Test
    void elNombreEsUnicoPorSubgrupoYAmbitoPeroSePuedeRepetirEnOtroConsultorio() {
        long a = crearConsultorio("Consultorio de nombres A");
        long b = crearConsultorio("Consultorio de nombres B");
        insertarAlimento(a, "PROPIO", null, "Guayaba");

        assertThatThrownBy(() -> insertarAlimento(a, "PROPIO", null, "Guayaba"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(e -> assertThat(sqlState(e)).isEqualTo("23505"));
        insertarAlimento(b, "PROPIO", null, "Guayaba");
        // Un alimento global con el mismo nombre tampoco se puede duplicar (NULLS NOT DISTINCT).
        assertThatThrownBy(() -> jdbc.update(
                        "INSERT INTO alimentos (subgrupo_id, nombre, cantidad, unidad_id) "
                                + "SELECT s.id, 'Manzana', 1, u.id FROM subgrupos_alimento s, unidades_medida u "
                                + "WHERE s.nombre = 'Frutas' AND u.nombre = 'pieza'"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(e -> assertThat(sqlState(e)).isEqualTo("23505"));
    }

    @Test
    void unConsultorioNoPuedeImportarDosVecesElMismoAlimentoExterno() {
        long a = crearConsultorio("Consultorio de importación A");
        long b = crearConsultorio("Consultorio de importación B");
        insertarAlimento(a, "USDA_FDC", "169910", "Manzana importada");

        assertThatThrownBy(() -> insertarAlimento(a, "USDA_FDC", "169910", "Manzana importada otra vez"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(e -> assertThat(sqlState(e)).isEqualTo("23505"));
        insertarAlimento(b, "USDA_FDC", "169910", "Manzana importada");
        // Un alimento del SMAE y otro de otra fuente con el mismo id externo no chocan.
        insertarAlimento(a, "OPEN_FOOD_FACTS", "169910", "Producto con el mismo número");
    }

    @Test
    void losNutrientesPor100gNoPuedenSerNegativos() {
        long consultorio = crearConsultorio("Consultorio de nutrientes");

        assertThatThrownBy(() -> jdbc.update(
                        "INSERT INTO alimentos (subgrupo_id, nombre, cantidad, unidad_id, consultorio_id, fuente, energia_kcal_100g) "
                                + "SELECT s.id, 'Negativo', 1, u.id, ?, 'PROPIO', -1 FROM subgrupos_alimento s, unidades_medida u "
                                + "WHERE s.nombre = 'Frutas' AND u.nombre = 'pieza'",
                        consultorio))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(e -> assertThat(sqlState(e)).isEqualTo("23514"));
    }

    @Test
    void unMenuSoloDeberiaUsarAlimentosGlobalesODelMismoConsultorio() {
        long a = crearConsultorio("Consultorio de menú A");
        long b = crearConsultorio("Consultorio de menú B");
        Long usuarioId = jdbc.queryForObject(
                "INSERT INTO usuarios (email, password_hash, rol) VALUES ('menu-aislamiento@prueba.mx', 'x', 'NUTRIOLOGO') RETURNING id",
                Long.class);
        jdbc.update("INSERT INTO nutriologos (usuario_id, consultorio_id, nombre, primer_apellido) VALUES (?, ?, 'N', 'P')",
                usuarioId, a);
        Long plan = jdbc.queryForObject(
                "INSERT INTO planes_alimentacion (consultorio_id, nutriologo_id, nombre, formula_geb, factor_actividad, "
                        + "kcal_objetivo, proteina_pct, lipidos_pct) "
                        + "VALUES (?, ?, 'Plantilla', 'MIFFLIN_ST_JEOR', 1.55, 1600, 20, 30) RETURNING id",
                Long.class, a, usuarioId);
        insertarAlimento(a, "PROPIO", null, "Propio de A");
        insertarAlimento(b, "PROPIO", null, "Propio de B");
        Long global = jdbc.queryForObject("SELECT id FROM alimentos WHERE nombre = 'Manzana'", Long.class);
        Long propioA = jdbc.queryForObject("SELECT id FROM alimentos WHERE nombre = 'Propio de A'", Long.class);
        Long propioB = jdbc.queryForObject("SELECT id FROM alimentos WHERE nombre = 'Propio de B'", Long.class);
        String insertar = "INSERT INTO menu_alimentos (consultorio_id, plan_id, dia_semana, tiempo_comida, alimento_id, equivalentes) "
                + "VALUES (?, ?, 1, 'DESAYUNO', ?, 1)";

        jdbc.update(insertar, a, plan, global);
        jdbc.update(insertar, a, plan, propioA);
        assertThatThrownBy(() -> jdbc.update(insertar, a, plan, propioB))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(e -> assertThat(sqlState(e)).isEqualTo("23514"));
        // Cambiar un renglón válido hacia el alimento de otro consultorio también se rechaza.
        assertThatThrownBy(() -> jdbc.update(
                        "UPDATE menu_alimentos SET alimento_id = ? WHERE plan_id = ? AND alimento_id = ?", propioB, plan, global))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(e -> assertThat(sqlState(e)).isEqualTo("23514"));
    }

    private long crearPaciente(long consultorioId) {
        return jdbc.queryForObject(
                "INSERT INTO pacientes (consultorio_id, nombre, primer_apellido, fecha_nacimiento, sexo) "
                        + "VALUES (?, 'P', 'P', '2000-01-01', 'F') RETURNING id",
                Long.class, consultorioId);
    }

    @Test
    void v3DeberiaCrearLasTablasDeLaAppDelPacienteYLasSuscripciones() {
        List<String> tablas = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public' "
                        + "AND table_name IN ('invitaciones', 'registros_progreso', 'dispositivos_push', 'notificaciones', "
                        + "'planes_suscripcion', 'suscripciones')",
                String.class);

        assertThat(tablas).containsExactlyInAnyOrder(
                "invitaciones", "registros_progreso", "dispositivos_push", "notificaciones", "planes_suscripcion", "suscripciones");
    }

    @Test
    void unaInvitacionPendienteDeberiaSerUnicaPorPacienteYUnaRevocadaNoEstorba() {
        long consultorio = crearConsultorio("Consultorio de invitaciones");
        long paciente = crearPaciente(consultorio);
        String insertar = "INSERT INTO invitaciones (consultorio_id, paciente_id, email, token_hash, expira_en) "
                + "VALUES (?, ?, 'ana@prueba.mx', ?, now() + interval '7 days')";

        jdbc.update(insertar, consultorio, paciente, "a".repeat(64));
        assertThatThrownBy(() -> jdbc.update(insertar, consultorio, paciente, "b".repeat(64)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(e -> assertThat(sqlState(e)).isEqualTo("23505"));
        // Al revocar la pendiente cabe una nueva; las revocadas se conservan como historial.
        jdbc.update("UPDATE invitaciones SET revocada_en = now() WHERE paciente_id = ?", paciente);
        jdbc.update(insertar, consultorio, paciente, "c".repeat(64));
    }

    @Test
    void registrosProgresoDeberiaRechazarDosRegistrosDelMismoDia() {
        long consultorio = crearConsultorio("Consultorio de progreso");
        long paciente = crearPaciente(consultorio);
        String insertar = "INSERT INTO registros_progreso (consultorio_id, paciente_id, fecha, peso_kg) VALUES (?, ?, ?::date, ?)";

        jdbc.update(insertar, consultorio, paciente, "2027-03-15", 67.3);
        assertThatThrownBy(() -> jdbc.update(insertar, consultorio, paciente, "2027-03-15", 67.0))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(e -> assertThat(sqlState(e)).isEqualTo("23505"));
        jdbc.update(insertar, consultorio, paciente, "2027-03-16", 67.0);
    }

    @Test
    void v3_1DeberiaAgregarElTipoYLaReferenciaALasNotificaciones() {
        long consultorio = crearConsultorio("Consultorio de notificaciones");
        Long usuario = jdbc.queryForObject(
                "INSERT INTO usuarios (email, password_hash, rol) VALUES ('notif@prueba.mx', 'x', 'PACIENTE') RETURNING id", Long.class);
        String insertar = "INSERT INTO notificaciones (usuario_id, tipo, titulo, mensaje, referencia_id) VALUES (?, ?, 't', 'm', ?)";

        jdbc.update(insertar, usuario, "PLAN", 39L);
        jdbc.update(insertar, usuario, "PROGRESO", null);
        assertThatThrownBy(() -> jdbc.update(insertar, usuario, "OTRO", null))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(e -> assertThat(sqlState(e)).isEqualTo("23514"));
        assertThat(consultorio).isPositive();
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
