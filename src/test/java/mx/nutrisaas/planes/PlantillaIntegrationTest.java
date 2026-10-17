package mx.nutrisaas.planes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.PruebaDeIntegracion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@PruebaDeIntegracion
class PlantillaIntegrationTest {

    private static final ZoneId ZONA = ZoneId.of("America/Mexico_City");

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;

    @Autowired
    PlantillaIntegrationTest(MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
    }

    private ResultActions enviar(MockHttpServletRequestBuilder peticion, Sesion sesion, Object cuerpo) throws Exception {
        return mockMvc.perform(ClienteApi.conSesion(peticion, sesion).contentType(MediaType.APPLICATION_JSON).content(api.aJson(cuerpo)));
    }

    private ResultActions leer(String ruta, Sesion sesion) throws Exception {
        return mockMvc.perform(ClienteApi.conSesion(get(ruta), sesion));
    }

    private Long id(ResultActions resultado) throws Exception {
        return ((Number) JsonPath.read(resultado.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    private short subgrupo(String nombre) {
        return jdbc.queryForObject("SELECT id FROM subgrupos_alimento WHERE nombre = ?", Short.class, nombre);
    }

    private Long alimento(String nombre) {
        return jdbc.queryForObject("SELECT id FROM alimentos WHERE nombre = ? AND consultorio_id IS NULL", Long.class, nombre);
    }

    private Long crearAna(Sesion sesion) throws Exception {
        Long id = api.crearPaciente(sesion, "Ana", "López", LocalDate.now().minusYears(31).minusMonths(2).toString());
        jdbc.update("UPDATE expedientes SET nivel_actividad = 'SEDENTARIO' WHERE paciente_id = ?", id);
        enviar(post("/api/pacientes/" + id + "/consultas"), sesion, Map.of("pesoKg", 68.5, "tallaCm", 162.0)).andExpect(status().isCreated());
        return id;
    }

    /** Plantilla con energía, distribución y menú. */
    private Long plantillaCompleta(Sesion sesion, String nombre) throws Exception {
        Long plantilla = id(enviar(post("/api/planes/plantillas"), sesion, Map.of("nombre", nombre)).andExpect(status().isCreated()));
        enviar(put("/api/planes/" + plantilla), sesion, Map.of("nombre", nombre, "formulaGeb", "MIFFLIN_ST_JEOR",
                "factorActividad", 1.55, "kcalObjetivo", 1600, "proteinaPct", 20, "lipidosPct", 30)).andExpect(status().isOk());
        enviar(put("/api/planes/" + plantilla + "/distribucion"), sesion, Map.of("celdas", List.of(
                Map.of("tiempoComida", "DESAYUNO", "subgrupoId", subgrupo("Cereales sin grasa"), "equivalentes", 2),
                Map.of("tiempoComida", "COMIDA", "subgrupoId", subgrupo("Verduras"), "equivalentes", 2),
                Map.of("tiempoComida", "COMIDA", "subgrupoId", subgrupo("Aceites y grasas sin proteína"), "equivalentes", 2))))
                .andExpect(status().isOk());
        enviar(put("/api/planes/" + plantilla + "/menu"), sesion, Map.of("elementos", List.of(
                Map.of("diaSemana", 1, "tiempoComida", "DESAYUNO", "alimentoId", alimento("Tortilla de maíz"), "equivalentes", 2),
                Map.of("diaSemana", 2, "tiempoComida", "COMIDA", "alimentoId", alimento("Aguacate"), "equivalentes", 1))))
                .andExpect(status().isOk());
        return plantilla;
    }

    @Test
    void deberiaCrearUnaPlantillaYUsarlaConAnaCopiandoDistribucionYMenu() throws Exception {
        Sesion sesion = api.registrar("Plantillas uso");
        Long ana = crearAna(sesion);
        Long plantilla = plantillaCompleta(sesion, "Plan hipocalórico");

        Long borrador = id(enviar(post("/api/pacientes/" + ana + "/planes"), sesion, Map.of("nombre", "Plan de Ana", "plantillaId", plantilla))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("BORRADOR"))
                .andExpect(jsonPath("$.pacienteId").value(ana))
                .andExpect(jsonPath("$.nombre").value("Plan de Ana"))
                .andExpect(jsonPath("$.kcalObjetivo").value(1600.0))
                .andExpect(jsonPath("$.proteinaPct").value(20.0))
                .andExpect(jsonPath("$.lipidosPct").value(30.0))
                // fórmula y factor del paciente; la consulta base es la más reciente
                .andExpect(jsonPath("$.formulaGeb").value("MIFFLIN_ST_JEOR"))
                .andExpect(jsonPath("$.factorActividad").value(1.55))
                .andExpect(jsonPath("$.consultaId").isNumber()));

        leer("/api/planes/" + borrador + "/distribucion", sesion)
                .andExpect(jsonPath("$.celdas.length()").value(3))
                .andExpect(jsonPath("$.totales.energiaKcal").value(2 * 70 + 2 * 25 + 2 * 45.0));
        leer("/api/planes/" + borrador + "/menu", sesion)
                .andExpect(jsonPath("$.tiempos[?(@.diaSemana == 1 && @.tiempoComida == 'DESAYUNO')].alimentos[0].porcion").value("2 piezas"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM menu_alimentos WHERE plan_id = ?", Integer.class, borrador)).isEqualTo(2);
        // La plantilla no cambió.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM menu_alimentos WHERE plan_id = ?", Integer.class, plantilla)).isEqualTo(2);
    }

    @Test
    void usarUnaPlantillaSinMedicionesDeberiaResponder422() throws Exception {
        Sesion sesion = api.registrar("Plantillas sin mediciones");
        Long sinConsultas = api.crearPaciente(sesion, "Beto", "Sin consultas");
        Long plantilla = plantillaCompleta(sesion, "Base");

        enviar(post("/api/pacientes/" + sinConsultas + "/planes"), sesion, Map.of("nombre", "Plan", "plantillaId", plantilla))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("El paciente no tiene mediciones registradas."));
    }

    @Test
    void plantillaIdDebeSerUnaPlantillaDelConsultorio() throws Exception {
        Sesion a = api.registrar("Plantillas ajenas A");
        Sesion b = api.registrar("Plantillas ajenas B");
        Long ana = crearAna(a);
        Long deB = plantillaCompleta(b, "Plantilla de B");
        Long planDeAna = id(enviar(post("/api/pacientes/" + ana + "/planes"), a, Map.of("nombre", "Plan")).andExpect(status().isCreated()));

        enviar(post("/api/pacientes/" + ana + "/planes"), a, Map.of("nombre", "X", "plantillaId", deB)).andExpect(status().isNotFound());
        enviar(post("/api/pacientes/" + ana + "/planes"), a, Map.of("nombre", "X", "plantillaId", planDeAna)).andExpect(status().isNotFound());
        enviar(post("/api/pacientes/" + ana + "/planes"), a, Map.of("nombre", "X", "plantillaId", 99_999_999)).andExpect(status().isNotFound());
    }

    @Test
    void guardarUnPlanComoPlantillaDeberiaCopiarTodoSinPacienteNiVigencia() throws Exception {
        Sesion sesion = api.registrar("Plantillas guardar");
        Long ana = crearAna(sesion);
        Long origen = id(enviar(post("/api/planes/plantillas"), sesion, Map.of("nombre", "Origen")));
        Long plan = id(enviar(post("/api/pacientes/" + ana + "/planes"), sesion, Map.of("nombre", "Plan de Ana", "plantillaId", plantillaCompleta(sesion, "Base"))));
        assertThat(origen).isNotNull();

        Long plantilla = id(enviar(post("/api/planes/" + plan + "/duplicar"), sesion, Map.of("comoPlantilla", true, "nombre", "Plan base de Ana"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pacienteId").doesNotExist())
                .andExpect(jsonPath("$.estado").value("PLANTILLA"))
                .andExpect(jsonPath("$.nombre").value("Plan base de Ana"))
                .andExpect(jsonPath("$.nutriologoId").value(sesion.usuarioId())));

        assertThat(jdbc.queryForObject("SELECT consulta_id IS NULL AND vigente_desde IS NULL FROM planes_alimentacion WHERE id = ?", Boolean.class, plantilla)).isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM distribucion_equivalentes WHERE plan_id = ?", Integer.class, plantilla)).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM menu_alimentos WHERE plan_id = ?", Integer.class, plantilla)).isEqualTo(2);
    }

    @Test
    void duplicarSinNombreDeberiaAgregarCopiaYParaElMismoPacienteConservarFormulaYFactor() throws Exception {
        Sesion sesion = api.registrar("Plantillas duplicar");
        Long ana = crearAna(sesion);
        Long plan = id(enviar(post("/api/pacientes/" + ana + "/planes"), sesion, Map.of("nombre", "Plan de Ana")));
        enviar(put("/api/planes/" + plan), sesion, Map.of("nombre", "Plan de Ana", "formulaGeb", "HARRIS_BENEDICT",
                "factorActividad", 1.2, "kcalObjetivo", 1800, "proteinaPct", 25, "lipidosPct", 30)).andExpect(status().isOk());
        enviar(put("/api/planes/" + plan + "/distribucion"), sesion, Map.of("celdas", List.of(
                Map.of("tiempoComida", "COMIDA", "subgrupoId", subgrupo("Verduras"), "equivalentes", 1)))).andExpect(status().isOk());
        enviar(post("/api/planes/" + plan + "/activar"), sesion, Map.of("desde", LocalDate.now(ZONA).toString())).andExpect(status().isOk());

        enviar(post("/api/planes/" + plan + "/duplicar"), sesion, Map.of("pacienteId", ana))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Plan de Ana (copia)"))
                .andExpect(jsonPath("$.estado").value("BORRADOR"))
                .andExpect(jsonPath("$.editable").value(true))
                .andExpect(jsonPath("$.formulaGeb").value("HARRIS_BENEDICT"))
                .andExpect(jsonPath("$.factorActividad").value(1.2))
                .andExpect(jsonPath("$.kcalObjetivo").value(1800.0));
    }

    @Test
    void duplicarDebeIndicarExactamenteUnDestino() throws Exception {
        Sesion sesion = api.registrar("Plantillas destino");
        Long ana = crearAna(sesion);
        Long plantilla = plantillaCompleta(sesion, "Base");

        enviar(post("/api/planes/" + plantilla + "/duplicar"), sesion, Map.of()).andExpect(status().isBadRequest());
        enviar(post("/api/planes/" + plantilla + "/duplicar"), sesion, Map.of("comoPlantilla", true, "pacienteId", ana)).andExpect(status().isBadRequest());
    }

    @Test
    void unPlanActivadoNoSeBorraPeroUnBorradorYUnaPlantillaSi() throws Exception {
        Sesion sesion = api.registrar("Plantillas borrar");
        Long ana = crearAna(sesion);
        Long plantilla = plantillaCompleta(sesion, "Base");
        Long activo = id(enviar(post("/api/pacientes/" + ana + "/planes"), sesion, Map.of("nombre", "Activo", "plantillaId", plantilla)));
        enviar(post("/api/planes/" + activo + "/activar"), sesion, Map.of("desde", LocalDate.now(ZONA).minusDays(10).toString())).andExpect(status().isOk());
        Long borrador = id(enviar(post("/api/pacientes/" + ana + "/planes"), sesion, Map.of("nombre", "Borrador", "plantillaId", plantilla)));
        Long programado = id(enviar(post("/api/pacientes/" + ana + "/planes"), sesion, Map.of("nombre", "Programado", "plantillaId", plantilla)));
        enviar(post("/api/planes/" + programado + "/activar"), sesion, Map.of("desde", LocalDate.now(ZONA).plusDays(20).toString())).andExpect(status().isOk());

        mockMvc.perform(ClienteApi.conSesion(delete("/api/planes/" + activo), sesion)).andExpect(status().isConflict());
        mockMvc.perform(ClienteApi.conSesion(delete("/api/planes/" + programado), sesion)).andExpect(status().isConflict());
        mockMvc.perform(ClienteApi.conSesion(delete("/api/planes/" + borrador), sesion)).andExpect(status().isNoContent());
        mockMvc.perform(ClienteApi.conSesion(delete("/api/planes/" + plantilla), sesion)).andExpect(status().isNoContent());

        leer("/api/planes/" + borrador, sesion).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM menu_alimentos WHERE plan_id IN (?, ?)", Integer.class, borrador, plantilla)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM planes_alimentacion WHERE id = ?", Integer.class, activo)).isEqualTo(1);
    }

    @Test
    void soloElAutorEditaOEliminaUnaPlantillaPeroTodosLaUsanYLaDuplican() throws Exception {
        Sesion autor = api.registrar("Plantillas autor");
        Sesion otro = api.agregarNutriologoConSesion(jdbc, autor, "Carlos");
        Long plantilla = plantillaCompleta(autor, "Plantilla de la autora");
        Long anaDeOtro = crearAna(otro);

        // El otro nutriólogo la ve (solo lectura) pero no la edita ni la elimina: 403.
        leer("/api/planes/" + plantilla, otro).andExpect(status().isOk()).andExpect(jsonPath("$.editable").value(false));
        leer("/api/planes/" + plantilla, autor).andExpect(jsonPath("$.editable").value(true));
        enviar(put("/api/planes/" + plantilla), otro, Map.of("nombre", "X", "formulaGeb", "MIFFLIN_ST_JEOR", "factorActividad", 1.55,
                "kcalObjetivo", 1600, "proteinaPct", 20, "lipidosPct", 30)).andExpect(status().isForbidden());
        enviar(put("/api/planes/" + plantilla + "/distribucion"), otro, Map.of("celdas", List.of())).andExpect(status().isForbidden());
        enviar(put("/api/planes/" + plantilla + "/menu"), otro, Map.of("elementos", List.of())).andExpect(status().isForbidden());
        mockMvc.perform(ClienteApi.conSesion(delete("/api/planes/" + plantilla), otro)).andExpect(status().isForbidden());

        // Pero la usa con su paciente y la duplica como suya.
        enviar(post("/api/pacientes/" + anaDeOtro + "/planes"), otro, Map.of("nombre", "Plan", "plantillaId", plantilla)).andExpect(status().isCreated());
        Long copia = id(enviar(post("/api/planes/" + plantilla + "/duplicar"), otro, Map.of("comoPlantilla", true))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nutriologoId").value(otro.usuarioId()))
                .andExpect(jsonPath("$.editable").value(true)));
        mockMvc.perform(ClienteApi.conSesion(delete("/api/planes/" + copia), otro)).andExpect(status().isNoContent());
        // La plantilla original sigue intacta y sin cambios.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM menu_alimentos WHERE plan_id = ?", Integer.class, plantilla)).isEqualTo(2);
    }

    @Test
    void elListadoSeparaPlantillasYPlanesDePacientesYBuscaPorNombre() throws Exception {
        Sesion autor = api.registrar("Plantillas listado");
        Sesion otro = api.agregarNutriologoConSesion(jdbc, autor, "Carlos");
        Long ana = crearAna(autor);
        Long plantilla = plantillaCompleta(autor, "Plan hipocalórico 100%");
        Long mantenimiento = plantillaCompleta(otro, "Mantenimiento");
        Long planDeAna = id(enviar(post("/api/pacientes/" + ana + "/planes"), autor, Map.of("nombre", "Plan febrero", "plantillaId", plantilla)));

        leer("/api/planes?tipo=PLANTILLA", otro)
                .andExpect(jsonPath("$.totalElementos").value(2))
                // (se filtra por id: JsonPath trata el % del nombre como formato)
                .andExpect(jsonPath("$.contenido[?(@.id == " + mantenimiento + ")].esMio").value(true))
                .andExpect(jsonPath("$.contenido[?(@.id == " + plantilla + ")].esMio").value(false))
                .andExpect(jsonPath("$.contenido[?(@.id == " + plantilla + ")].autorNombre").value("Laura Méndez"))
                .andExpect(jsonPath("$.contenido[?(@.id == " + plantilla + ")].hidratosPct").value(50.0))
                .andExpect(jsonPath("$.contenido[?(@.id == " + plantilla + ")].actualizadoEn").isNotEmpty());
        leer("/api/planes?tipo=PLANTILLA&q=HIPO", autor).andExpect(jsonPath("$.totalElementos").value(1));
        // Los comodines de LIKE se buscan como texto.
        for (String comodin : new String[] {"100%", "%"}) {
            mockMvc.perform(ClienteApi.conSesion(get("/api/planes").param("tipo", "PLANTILLA").param("q", comodin), autor))
                    .andExpect(jsonPath("$.totalElementos").value(1));
        }
        mockMvc.perform(ClienteApi.conSesion(get("/api/planes").param("tipo", "PLANTILLA").param("q", "_"), autor))
                .andExpect(jsonPath("$.totalElementos").value(0));
        leer("/api/planes?tipo=PACIENTE", autor)
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].id").value(planDeAna))
                .andExpect(jsonPath("$.contenido[0].pacienteNombre").value("Ana López"))
                .andExpect(jsonPath("$.contenido[0].estado").value("BORRADOR"));
        leer("/api/planes?tipo=INVENTADO", autor).andExpect(status().isBadRequest());
        leer("/api/planes", autor).andExpect(status().isBadRequest());
    }

    @Test
    void lasPlantillasYLosPlanesSonDelConsultorio() throws Exception {
        Sesion a = api.registrar("Plantillas aislamiento A");
        Sesion b = api.registrar("Plantillas aislamiento B");
        Long plantilla = plantillaCompleta(a, "Solo de A");

        leer("/api/planes?tipo=PLANTILLA", b).andExpect(jsonPath("$.totalElementos").value(0));
        leer("/api/planes/" + plantilla, b).andExpect(status().isNotFound());
        enviar(post("/api/planes/" + plantilla + "/duplicar"), b, Map.of("comoPlantilla", true)).andExpect(status().isNotFound());
        mockMvc.perform(ClienteApi.conSesion(delete("/api/planes/" + plantilla), b)).andExpect(status().isNotFound());
    }

    @Test
    void validaElNombreDeLaPlantillaYRequiereSesion() throws Exception {
        Sesion sesion = api.registrar("Plantillas validación");

        enviar(post("/api/planes/plantillas"), sesion, Map.of("nombre", "  ")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/planes?tipo=PLANTILLA")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/planes/plantillas").contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"x\"}"))
                .andExpect(status().isUnauthorized());
    }
}
