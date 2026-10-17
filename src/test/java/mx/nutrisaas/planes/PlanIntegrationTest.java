package mx.nutrisaas.planes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.PruebaDeIntegracion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@PruebaDeIntegracion
class PlanIntegrationTest {

    private static final ZoneId ZONA = ZoneId.of("America/Mexico_City");

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;

    @Autowired
    PlanIntegrationTest(MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
    }

    private static LocalDate hoy() {
        return LocalDate.now(ZONA);
    }

    private Long crearAna(Sesion sesion) throws Exception {
        String nacimiento = LocalDate.now().minusYears(31).minusMonths(2).toString();
        Long id = api.crearPaciente(sesion, "Ana", "López", nacimiento);
        jdbc.update("UPDATE expedientes SET nivel_actividad = 'SEDENTARIO' WHERE paciente_id = ?", id);
        mockMvc.perform(ClienteApi.conSesion(post("/api/pacientes/" + id + "/consultas"), sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of("pesoKg", 68.5, "tallaCm", 162.0))))
                .andExpect(status().isCreated());
        return id;
    }

    private ResultActions json(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder peticion, Sesion sesion, Object cuerpo)
            throws Exception {
        return mockMvc.perform(ClienteApi.conSesion(peticion, sesion).contentType(MediaType.APPLICATION_JSON).content(api.aJson(cuerpo)));
    }

    private Long crearPlan(Sesion sesion, Long pacienteId, String nombre) throws Exception {
        String cuerpo = json(post("/api/pacientes/" + pacienteId + "/planes"), sesion, Map.of("nombre", nombre))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
    }

    private Map<String, Object> requerimiento(String nombre, int kcal, int proteina, int lipidos) {
        Map<String, Object> cuerpo = new HashMap<>();
        cuerpo.put("nombre", nombre);
        cuerpo.put("formulaGeb", "MIFFLIN_ST_JEOR");
        cuerpo.put("factorActividad", 1.55);
        cuerpo.put("kcalObjetivo", kcal);
        cuerpo.put("proteinaPct", proteina);
        cuerpo.put("lipidosPct", lipidos);
        return cuerpo;
    }

    private short subgrupo(String nombre) {
        return jdbc.queryForObject("SELECT id FROM subgrupos_alimento WHERE nombre = ?", Short.class, nombre);
    }

    /** La cuadrícula de la pantalla plan_distribucion (Ana): 1,607.5 kcal. */
    private Map<String, Object> distribucionDeAna() {
        String[] tiempos = {"DESAYUNO", "COLACION_MATUTINA", "COMIDA", "COLACION_VESPERTINA", "CENA"};
        Object[][] filas = {
            {"Verduras", 1, 0, 2, 0, 1},
            {"Frutas", 1, 1, 0, 0, 0},
            {"Cereales sin grasa", 2, 0, 3, 0, 2},
            {"Leguminosas", 0, 0, 1, 0, 0},
            {"Muy bajo aporte de grasa", 0, 0, 2, 0, 1},
            {"Moderado aporte de grasa", 1, 0, 0, 0, 1},
            {"Leche descremada", 1, 0, 0, 0.5, 0},
            {"Aceites y grasas sin proteína", 1, 0, 2, 0, 2},
            {"Aceites y grasas con proteína", 0, 1, 0, 1, 0}
        };
        List<Map<String, Object>> celdas = new ArrayList<>();
        for (Object[] fila : filas) {
            for (int i = 0; i < tiempos.length; i++) {
                // Se envían también las celdas en 0: el servidor no debe guardarlas.
                celdas.add(Map.of("tiempoComida", tiempos[i], "subgrupoId", subgrupo((String) fila[0]),
                        "equivalentes", ((Number) fila[i + 1]).doubleValue()));
            }
        }
        return Map.of("celdas", celdas);
    }

    private Long planConDistribucion(Sesion sesion, Long pacienteId, String nombre) throws Exception {
        Long plan = crearPlan(sesion, pacienteId, nombre);
        json(put("/api/planes/" + plan), sesion, requerimiento(nombre, 1600, 20, 30)).andExpect(status().isOk());
        json(put("/api/planes/" + plan + "/distribucion"), sesion, distribucionDeAna()).andExpect(status().isOk());
        return plan;
    }

    @Test
    void deberiaRecorrerCrearRequerimientoDistribucionYActivar() throws Exception {
        Sesion sesion = api.registrar("Planes flujo");
        Long ana = crearAna(sesion);

        Long plan = crearPlan(sesion, ana, "Plan febrero 2027");
        mockMvc.perform(ClienteApi.conSesion(get("/api/planes/" + plan), sesion))
                .andExpect(jsonPath("$.estado").value("BORRADOR"))
                .andExpect(jsonPath("$.editable").value(true))
                .andExpect(jsonPath("$.formulaGeb").value("MIFFLIN_ST_JEOR"))
                .andExpect(jsonPath("$.factorActividad").value(1.55))
                .andExpect(jsonPath("$.kcalObjetivo").value(2141.0))
                .andExpect(jsonPath("$.proteinaPct").value(20.0))
                .andExpect(jsonPath("$.lipidosPct").value(30.0))
                .andExpect(jsonPath("$.hidratosPct").value(50.0));

        json(put("/api/planes/" + plan), sesion, requerimiento("Plan febrero 2027", 1600, 20, 30))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kcalObjetivo").value(1600.0));

        json(put("/api/planes/" + plan + "/distribucion"), sesion, distribucionDeAna())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totales.energiaKcal").value(1607.5))
                .andExpect(jsonPath("$.totales.proteinaG").value(84.5))
                .andExpect(jsonPath("$.totales.lipidosG").value(52.0))
                .andExpect(jsonPath("$.totales.hidratosG").value(195.0))
                .andExpect(jsonPath("$.adecuacion.energia.porcentaje").value(100.5))
                .andExpect(jsonPath("$.adecuacion.proteina.porcentaje").value(105.6))
                .andExpect(jsonPath("$.adecuacion.lipidos.porcentaje").value(97.5))
                .andExpect(jsonPath("$.adecuacion.hidratos.porcentaje").value(97.5))
                .andExpect(jsonPath("$.adecuacion.energia.adecuada").value(true))
                .andExpect(jsonPath("$.energiaPorTiempo[?(@.tiempoComida == 'DESAYUNO')].kcal").value(440.0))
                .andExpect(jsonPath("$.energiaPorTiempo[?(@.tiempoComida == 'COLACION_VESPERTINA')].kcal").value(117.5))
                .andExpect(jsonPath("$.filas.length()").value(9));

        // Las celdas en 0 no se guardan.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM distribucion_equivalentes WHERE plan_id = ?", Integer.class, plan))
                .isEqualTo(20);
        mockMvc.perform(ClienteApi.conSesion(get("/api/planes/" + plan + "/distribucion"), sesion))
                .andExpect(jsonPath("$.celdas.length()").value(20))
                .andExpect(jsonPath("$.totales.energiaKcal").value(1607.5));

        json(post("/api/planes/" + plan + "/activar"), sesion, Map.of("desde", hoy().plusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PROGRAMADO"))
                .andExpect(jsonPath("$.editable").value(false))
                .andExpect(jsonPath("$.vigenteHasta").doesNotExist());
        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes/" + ana + "/planes"), sesion))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].estadoEtiqueta").value("Programado"));
    }

    @Test
    void alActivarUnSegundoPlanElPrimeroDeberiaCerrarseUnDiaAntes() throws Exception {
        Sesion sesion = api.registrar("Planes cierre");
        Long ana = crearAna(sesion);
        Long primero = planConDistribucion(sesion, ana, "Plan 1");
        Long segundo = planConDistribucion(sesion, ana, "Plan 2");
        LocalDate inicio = hoy().minusDays(30);
        LocalDate nuevo = hoy();

        json(post("/api/planes/" + primero + "/activar"), sesion, Map.of("desde", inicio.toString())).andExpect(status().isOk());
        mockMvc.perform(ClienteApi.conSesion(get("/api/planes/" + primero), sesion)).andExpect(jsonPath("$.estado").value("VIGENTE"));
        json(post("/api/planes/" + segundo + "/activar"), sesion, Map.of("desde", nuevo.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("VIGENTE"));

        mockMvc.perform(ClienteApi.conSesion(get("/api/planes/" + primero), sesion))
                .andExpect(jsonPath("$.estado").value("FINALIZADO"))
                .andExpect(jsonPath("$.vigenteHasta").value(nuevo.minusDays(1).toString()));
        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM planes_alimentacion WHERE paciente_id = ? AND vigente_desde IS NOT NULL "
                                + "AND daterange(vigente_desde, vigente_hasta, '[]') @> ?::date",
                        Integer.class, ana, nuevo))
                .isEqualTo(1);
    }

    @Test
    void noDeberiaActivarUnPlanSiOtroEmpiezaElMismoDiaODespues() throws Exception {
        Sesion sesion = api.registrar("Planes fechas");
        Long ana = crearAna(sesion);
        Long primero = planConDistribucion(sesion, ana, "Plan 1");
        Long segundo = planConDistribucion(sesion, ana, "Plan 2");
        json(post("/api/planes/" + primero + "/activar"), sesion, Map.of("desde", hoy().toString())).andExpect(status().isOk());

        json(post("/api/planes/" + segundo + "/activar"), sesion, Map.of("desde", hoy().toString()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("elige una fecha posterior")));
        json(post("/api/planes/" + segundo + "/activar"), sesion, Map.of("desde", hoy().minusDays(5).toString()))
                .andExpect(status().isConflict());
        // El primero no se tocó.
        mockMvc.perform(ClienteApi.conSesion(get("/api/planes/" + primero), sesion)).andExpect(jsonPath("$.vigenteHasta").doesNotExist());
    }

    @Test
    void unPlanActivoNoDeberiaEditarseNiReactivarse() throws Exception {
        Sesion sesion = api.registrar("Planes activo");
        Long ana = crearAna(sesion);
        Long plan = planConDistribucion(sesion, ana, "Plan activo");
        json(post("/api/planes/" + plan + "/activar"), sesion, Map.of("desde", hoy().toString())).andExpect(status().isOk());

        String mensaje = "El plan ya está activo; duplícalo para hacer cambios.";
        json(put("/api/planes/" + plan), sesion, requerimiento("Otro", 1800, 20, 30))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(mensaje));
        json(put("/api/planes/" + plan + "/distribucion"), sesion, Map.of("celdas", List.of()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(mensaje));
        json(post("/api/planes/" + plan + "/activar"), sesion, Map.of("desde", hoy().plusDays(3).toString()))
                .andExpect(status().isConflict());
    }

    @Test
    void deberiaValidarElRequerimientoYLaCuadricula() throws Exception {
        Sesion sesion = api.registrar("Planes validación");
        Long ana = crearAna(sesion);
        Long plan = crearPlan(sesion, ana, "Plan");

        json(put("/api/planes/" + plan), sesion, requerimiento("Plan", 1600, 60, 40)).andExpect(status().isBadRequest());
        json(put("/api/planes/" + plan), sesion, requerimiento("Plan", 599, 20, 30)).andExpect(status().isBadRequest());
        Map<String, Object> factor = requerimiento("Plan", 1600, 20, 30);
        factor.put("factorActividad", 2.6);
        json(put("/api/planes/" + plan), sesion, factor).andExpect(status().isBadRequest());
        Map<String, Object> formula = requerimiento("Plan", 1600, 20, 30);
        formula.put("formulaGeb", "INVENTADA");
        json(put("/api/planes/" + plan), sesion, formula).andExpect(status().isBadRequest());

        short verduras = subgrupo("Verduras");
        json(put("/api/planes/" + plan + "/distribucion"), sesion,
                        Map.of("celdas", List.of(Map.of("tiempoComida", "COMIDA", "subgrupoId", verduras, "equivalentes", 1.3))))
                .andExpect(status().isBadRequest());
        json(put("/api/planes/" + plan + "/distribucion"), sesion,
                        Map.of("celdas", List.of(
                                Map.of("tiempoComida", "COMIDA", "subgrupoId", verduras, "equivalentes", 1),
                                Map.of("tiempoComida", "COMIDA", "subgrupoId", verduras, "equivalentes", 2))))
                .andExpect(status().isBadRequest());
        json(put("/api/planes/" + plan + "/distribucion"), sesion,
                        Map.of("celdas", List.of(Map.of("tiempoComida", "MEDIANOCHE", "subgrupoId", verduras, "equivalentes", 1))))
                .andExpect(status().isBadRequest());
        json(put("/api/planes/" + plan + "/distribucion"), sesion,
                        Map.of("celdas", List.of(Map.of("tiempoComida", "COMIDA", "subgrupoId", 9999, "equivalentes", 1))))
                .andExpect(status().isBadRequest());
        json(put("/api/planes/" + plan + "/distribucion"), sesion,
                        Map.of("celdas", List.of(Map.of("tiempoComida", "COMIDA", "subgrupoId", verduras, "equivalentes", -1))))
                .andExpect(status().isBadRequest());
        json(put("/api/planes/" + plan + "/distribucion"), sesion,
                        Map.of("celdas", List.of(Map.of("tiempoComida", "COMIDA", "subgrupoId", verduras, "equivalentes", 0.5))))
                .andExpect(status().isOk());
    }

    @Test
    void reemplazarLaDistribucionDeberiaBorrarLaAnterior() throws Exception {
        Sesion sesion = api.registrar("Planes reemplazo");
        Long ana = crearAna(sesion);
        Long plan = planConDistribucion(sesion, ana, "Plan");
        short frutas = subgrupo("Frutas");

        json(put("/api/planes/" + plan + "/distribucion"), sesion,
                        Map.of("celdas", List.of(Map.of("tiempoComida", "DESAYUNO", "subgrupoId", frutas, "equivalentes", 2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.celdas.length()").value(1))
                .andExpect(jsonPath("$.totales.energiaKcal").value(120.0));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM distribucion_equivalentes WHERE plan_id = ?", Integer.class, plan)).isEqualTo(1);
    }

    @Test
    void noDeberiaActivarSinDistribucionNiCrearSinMediciones() throws Exception {
        Sesion sesion = api.registrar("Planes reglas");
        Long ana = crearAna(sesion);
        Long vacio = crearPlan(sesion, ana, "Vacío");
        Long sinConsultas = api.crearPaciente(sesion, "Beto", "Sin consultas");

        json(post("/api/planes/" + vacio + "/activar"), sesion, Map.of("desde", hoy().toString()))
                .andExpect(status().isUnprocessableEntity());
        json(post("/api/pacientes/" + sinConsultas + "/planes"), sesion, Map.of("nombre", "Plan"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("El paciente no tiene mediciones registradas."));
        json(post("/api/pacientes/" + ana + "/planes"), sesion, Map.of("nombre", "Plan", "plantillaId", 99_999_999))
                .andExpect(status().isNotFound());
        json(post("/api/pacientes/" + ana + "/planes"), sesion, Map.of("nombre", " ")).andExpect(status().isBadRequest());
    }

    @Test
    void deberiaRegistrarLaBitacoraDelPlan() throws Exception {
        Sesion sesion = api.registrar("Planes bitácora");
        Long ana = crearAna(sesion);
        Long plan = planConDistribucion(sesion, ana, "Plan");
        json(post("/api/planes/" + plan + "/activar"), sesion, Map.of("desde", hoy().toString())).andExpect(status().isOk());

        for (String accion : new String[] {"CREAR_PLAN", "EDITAR_PLAN", "ACTIVAR_PLAN"}) {
            Integer filas = jdbc.queryForObject(
                    "SELECT count(*) FROM bitacora_accesos WHERE accion = ? AND recurso = 'PLAN' AND recurso_id = ? "
                            + "AND consultorio_id = ? AND usuario_id = ? AND resultado = 'EXITO'",
                    Integer.class, accion, plan, sesion.consultorioId(), sesion.usuarioId());
            assertThat(filas).as(accion).isGreaterThanOrEqualTo(1);
        }
    }

    @Test
    void unPlanOUnPacienteDeOtroConsultorioDeberianResponder404() throws Exception {
        Sesion a = api.registrar("Planes aislamiento A");
        Sesion b = api.registrar("Planes aislamiento B");
        Long anaDeA = crearAna(a);
        Long planDeA = planConDistribucion(a, anaDeA, "Plan de A");

        mockMvc.perform(ClienteApi.conSesion(get("/api/planes/" + planDeA), b)).andExpect(status().isNotFound());
        mockMvc.perform(ClienteApi.conSesion(get("/api/planes/" + planDeA + "/distribucion"), b)).andExpect(status().isNotFound());
        json(put("/api/planes/" + planDeA), b, requerimiento("X", 1600, 20, 30)).andExpect(status().isNotFound());
        json(put("/api/planes/" + planDeA + "/distribucion"), b, Map.of("celdas", List.of())).andExpect(status().isNotFound());
        json(post("/api/planes/" + planDeA + "/activar"), b, Map.of("desde", hoy().toString())).andExpect(status().isNotFound());
        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes/" + anaDeA + "/planes"), b)).andExpect(status().isNotFound());
        json(post("/api/pacientes/" + anaDeA + "/planes"), b, Map.of("nombre", "Plan")).andExpect(status().isNotFound());
    }

    @Test
    void dosActivacionesSimultaneasDelMismoPacienteDeberianDejarUnSoloPlanVigente() throws Exception {
        Sesion sesion = api.registrar("Planes concurrencia");
        Long ana = crearAna(sesion);
        Long uno = planConDistribucion(sesion, ana, "Plan 1");
        Long dos = planConDistribucion(sesion, ana, "Plan 2");
        String desde = hoy().toString();

        CountDownLatch salida = new CountDownLatch(1);
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        try {
            List<Future<Integer>> resultados = new ArrayList<>();
            for (Long plan : List.of(uno, dos)) {
                resultados.add(hilos.submit(() -> {
                    salida.await();
                    return json(post("/api/planes/" + plan + "/activar"), sesion, Map.of("desde", desde))
                            .andReturn().getResponse().getStatus();
                }));
            }
            salida.countDown();
            List<Integer> codigos = new ArrayList<>();
            for (Future<Integer> resultado : resultados) {
                codigos.add(resultado.get());
            }

            assertThat(codigos).containsExactlyInAnyOrder(200, 409);
        } finally {
            hilos.shutdownNow();
        }
        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM planes_alimentacion WHERE paciente_id = ? AND vigente_desde IS NOT NULL",
                        Integer.class, ana))
                .isEqualTo(1);
    }

    @Test
    void sinSesionDeberiaResponder401() throws Exception {
        mockMvc.perform(get("/api/planes/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/pacientes/1/planes")).andExpect(status().isUnauthorized());
    }
}
