package mx.nutrisaas.catalogo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import mx.nutrisaas.catalogo.domain.Alimento;
import mx.nutrisaas.catalogo.repository.AlimentoRepository;
import mx.nutrisaas.support.ContenedorPostgresConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** Búsqueda por similitud (pg_trgm) contra PostgreSQL real, con los alimentos de desarrollo. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(ContenedorPostgresConfig.class)
class AlimentoRepositoryTest {

    private static final long TODOS = AlimentoRepository.SIN_FILTRO;

    private final AlimentoRepository repositorio;
    private final JdbcTemplate jdbc;

    @Autowired
    AlimentoRepositoryTest(AlimentoRepository repositorio, JdbcTemplate jdbc) {
        this.repositorio = repositorio;
        this.jdbc = jdbc;
    }

    private long consultorioA;
    private long consultorioB;

    @BeforeEach
    void crearConsultorios() {
        consultorioA = crearConsultorio("Consultorio A del catálogo");
        consultorioB = crearConsultorio("Consultorio B del catálogo");
    }

    private long crearConsultorio(String nombre) {
        return jdbc.queryForObject("INSERT INTO consultorios (nombre) VALUES (?) RETURNING id", Long.class, nombre);
    }

    private void insertarAlimentoPropio(long consultorioId, String nombre, String subgrupo, String fuente, String fuenteId) {
        jdbc.update(
                "INSERT INTO alimentos (subgrupo_id, nombre, cantidad, unidad_id, consultorio_id, fuente, fuente_id) "
                        + "SELECT s.id, ?, 1, u.id, ?, ?, ? FROM subgrupos_alimento s, unidades_medida u "
                        + "WHERE s.nombre = ? AND u.nombre = 'pieza'",
                nombre, consultorioId, fuente, fuenteId, subgrupo);
    }

    private List<String> nombres(String texto, long grupoId, long subgrupoId, int tamano) {
        return nombres(texto, grupoId, subgrupoId, consultorioA, AlimentoRepository.TODAS_LAS_FUENTES, tamano);
    }

    private List<String> nombres(String texto, long grupoId, long subgrupoId, long consultorioId, String fuente, int tamano) {
        String limpio = texto.toLowerCase();
        return repositorio
                .buscar(limpio.replace("%", "\\%").replace("_", "\\_"), limpio, grupoId, subgrupoId, consultorioId, fuente,
                        PageRequest.of(0, tamano))
                .map(Alimento::getNombre)
                .getContent();
    }

    private long idDeSubgrupo(String nombre) {
        return jdbc.queryForObject("SELECT id FROM subgrupos_alimento WHERE nombre = ?", Long.class, nombre);
    }

    @Test
    void deberiaEncontrarTortillaDeMaizAunqueElTextoTengaUnErrorDeEscritura() {
        assertThat(nombres("tortila", TODOS, TODOS, 20)).contains("Tortilla de maíz");
    }

    @Test
    void deberiaOrdenarPrimeroLosNombresMasParecidosAlTexto() {
        List<String> resultado = nombres("tortilla de maiz", TODOS, TODOS, 20);

        assertThat(resultado.get(0)).isEqualTo("Tortilla de maíz");
    }

    @Test
    void deberiaEncontrarPorCoincidenciaParcialDelNombre() {
        assertThat(nombres("pollo", TODOS, TODOS, 20)).containsExactly("Pechuga de pollo sin piel");
        assertThat(nombres("LECHE", TODOS, TODOS, 20)).contains("Leche descremada", "Leche entera");
    }

    @Test
    void sinTextoDeberiaListarTodosLosAlimentosActivosPorNombre() {
        List<String> todos = nombres("", TODOS, TODOS, 100);

        assertThat(todos).hasSizeGreaterThanOrEqualTo(30).isSorted();
    }

    @Test
    void deberiaFiltrarPorSubgrupo() {
        long cerealesSinGrasa = idDeSubgrupo("Cereales sin grasa");

        assertThat(nombres("", TODOS, cerealesSinGrasa, 100))
                .contains("Tortilla de maíz", "Bolillo sin migajón", "Avena en hojuelas")
                .doesNotContain("Manzana");
    }

    @Test
    void deberiaFiltrarPorGrupo() {
        long frutas = jdbc.queryForObject("SELECT id FROM grupos_alimento WHERE nombre = 'Frutas'", Long.class);

        assertThat(nombres("", frutas, TODOS, 100)).contains("Manzana", "Papaya picada").doesNotContain("Tortilla de maíz");
    }

    @Test
    void deberiaCombinarTextoYFiltros() {
        long leguminosas = idDeSubgrupo("Leguminosas");

        assertThat(nombres("frijol", TODOS, leguminosas, 20)).containsExactly("Frijoles cocidos");
        assertThat(nombres("frijol", TODOS, idDeSubgrupo("Frutas"), 20)).isEmpty();
    }

    @Test
    void noDeberiaDevolverAlimentosInactivos() {
        jdbc.update("UPDATE alimentos SET activo = false WHERE nombre = 'Manzana'");

        assertThat(nombres("manzana", TODOS, TODOS, 20)).isEmpty();
        assertThat(nombres("", TODOS, TODOS, 100)).doesNotContain("Manzana");
    }

    @Test
    void noDeberiaTratarLosComodinesDeLikeComoComodines() {
        assertThat(nombres("%", TODOS, TODOS, 100)).isEmpty();
        assertThat(nombres("_", TODOS, TODOS, 100)).isEmpty();
        assertThat(nombres("%%", TODOS, TODOS, 100)).isEmpty();
    }

    @Test
    void deberiaPaginarYContarElTotal() {
        var primera = repositorio.buscar("", "", TODOS, TODOS, consultorioA, "", PageRequest.of(0, 10));
        var segunda = repositorio.buscar("", "", TODOS, TODOS, consultorioA, "", PageRequest.of(1, 10));

        assertThat(primera.getContent()).hasSize(10);
        assertThat(primera.getTotalElements()).isGreaterThanOrEqualTo(30);
        assertThat(segunda.getContent()).extracting(Alimento::getId).doesNotContainAnyElementsOf(
                primera.getContent().stream().map(Alimento::getId).toList());
    }

    @Test
    void laBusquedaDeberiaPoderUsarElIndiceDeTrigramas() {
        // Con pocas filas el planificador prefiere recorrer la tabla; se desactiva para comprobar que el índice aplica.
        jdbc.execute("SET LOCAL enable_seqscan = off");
        List<String> plan = jdbc.queryForList(
                "EXPLAIN SELECT id FROM alimentos WHERE lower(nombre) % 'tortila' OR lower(nombre) LIKE '%tortila%'",
                String.class);

        assertThat(String.join("\n", plan)).contains("ix_alimentos_nombre_trgm");
    }

    @Test
    void deberiaMostrarLosAlimentosGlobalesMasLosDelConsultorioSolicitante() {
        insertarAlimentoPropio(consultorioA, "Tamal oaxaqueño", "Cereales con grasa", "PROPIO", null);
        insertarAlimentoPropio(consultorioB, "Tlayuda", "Cereales con grasa", "PROPIO", null);

        List<String> deA = nombres("", TODOS, TODOS, 100);
        List<String> deB = nombres("", TODOS, TODOS, consultorioB, AlimentoRepository.TODAS_LAS_FUENTES, 100);

        assertThat(deA).contains("Tamal oaxaqueño", "Tortilla de maíz").doesNotContain("Tlayuda");
        assertThat(deB).contains("Tlayuda", "Tortilla de maíz").doesNotContain("Tamal oaxaqueño");
    }

    @Test
    void noDeberiaEncontrarPorBusquedaLosAlimentosDeOtroConsultorio() {
        insertarAlimentoPropio(consultorioB, "Chapulines con limón", "Muy bajo aporte de grasa", "PROPIO", null);

        assertThat(nombres("chapulines", TODOS, TODOS, 20)).isEmpty();
        assertThat(nombres("chapulines", TODOS, TODOS, consultorioB, "", 20)).containsExactly("Chapulines con limón");
    }

    @Test
    void deberiaFiltrarPorFuente() {
        insertarAlimentoPropio(consultorioA, "Manzana Fuji", "Frutas", "USDA_FDC", "1750339");
        insertarAlimentoPropio(consultorioA, "Pera criolla", "Frutas", "PROPIO", null);

        assertThat(nombres("", TODOS, TODOS, consultorioA, "USDA_FDC", 100)).containsExactly("Manzana Fuji");
        assertThat(nombres("", TODOS, TODOS, consultorioA, "PROPIO", 100)).containsExactly("Pera criolla");
        assertThat(nombres("", TODOS, TODOS, consultorioA, "SMAE", 100)).contains("Manzana").doesNotContain("Manzana Fuji", "Pera criolla");
    }

    @Test
    void noDeberiaDevolverLosAlimentosInactivosDelConsultorio() {
        insertarAlimentoPropio(consultorioA, "Elote asado", "Cereales sin grasa", "PROPIO", null);
        jdbc.update("UPDATE alimentos SET activo = false WHERE nombre = 'Elote asado'");

        assertThat(nombres("elote", TODOS, TODOS, 20)).isEmpty();
    }

    @Test
    void buscarAccesibleDeberiaDevolverGlobalesYPropiosPeroNoLosDeOtroConsultorio() {
        insertarAlimentoPropio(consultorioB, "Mole poblano", "Alto aporte de grasa", "PROPIO", null);
        Long idDeB = jdbc.queryForObject("SELECT id FROM alimentos WHERE nombre = 'Mole poblano'", Long.class);
        Long idGlobal = jdbc.queryForObject("SELECT id FROM alimentos WHERE nombre = 'Manzana'", Long.class);

        assertThat(repositorio.buscarAccesible(idGlobal, consultorioA)).isPresent();
        assertThat(repositorio.buscarAccesible(idDeB, consultorioB)).isPresent();
        assertThat(repositorio.buscarAccesible(idDeB, consultorioA)).isEmpty();
    }
}
