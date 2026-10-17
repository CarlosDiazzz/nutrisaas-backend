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

/** El menú del lunes de la pantalla plan_menu, con el plan de Ana. */
@PruebaDeIntegracion
class MenuIntegrationTest {

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;

    @Autowired
    MenuIntegrationTest(MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
    }

    private ResultActions enviar(MockHttpServletRequestBuilder peticion, Sesion sesion, Object cuerpo) throws Exception {
        return mockMvc.perform(ClienteApi.conSesion(peticion, sesion).contentType(MediaType.APPLICATION_JSON).content(api.aJson(cuerpo)));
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
        enviar(post("/api/pacientes/" + id + "/consultas"), sesion, Map.of("pesoKg", 68.5, "tallaCm", 162.0))
                .andExpect(status().isCreated());
        enviar(post("/api/pacientes/" + id + "/alergias"), sesion, Map.of("sustancia", "Lactosa", "tipo", "INTOLERANCIA"))
                .andExpect(status().isCreated());
        enviar(post("/api/pacientes/" + id + "/alergias"), sesion, Map.of("sustancia", "Nuez", "tipo", "ALERGIA"))
                .andExpect(status().isCreated());
        return id;
    }

    /** La distribución de Ana (plan_distribucion). */
    private Long planDeAna(Sesion sesion, Long ana) throws Exception {
        String cuerpo = enviar(post("/api/pacientes/" + ana + "/planes"), sesion, Map.of("nombre", "Plan febrero 2027"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Long plan = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
        String[] tiempos = {"DESAYUNO", "COLACION_MATUTINA", "COMIDA", "COLACION_VESPERTINA", "CENA"};
        Object[][] filas = {
            {"Verduras", 1, 0, 2, 0, 1}, {"Frutas", 1, 1, 0, 0, 0}, {"Cereales sin grasa", 2, 0, 3, 0, 2},
            {"Leguminosas", 0, 0, 1, 0, 0}, {"Muy bajo aporte de grasa", 0, 0, 2, 0, 1},
            {"Moderado aporte de grasa", 1, 0, 0, 0, 1}, {"Leche descremada", 1, 0, 0, 0.5, 0},
            {"Aceites y grasas sin proteína", 1, 0, 2, 0, 2}, {"Aceites y grasas con proteína", 0, 1, 0, 1, 0}
        };
        List<Map<String, Object>> celdas = new ArrayList<>();
        for (Object[] fila : filas) {
            for (int i = 0; i < tiempos.length; i++) {
                celdas.add(Map.of("tiempoComida", tiempos[i], "subgrupoId", subgrupo((String) fila[0]),
                        "equivalentes", ((Number) fila[i + 1]).doubleValue()));
            }
        }
        enviar(put("/api/planes/" + plan + "/distribucion"), sesion, Map.of("celdas", celdas)).andExpect(status().isOk());
        return plan;
    }

    private Map<String, Object> elemento(int dia, String tiempo, String nombre, double equivalentes) {
        return Map.of("diaSemana", dia, "tiempoComida", tiempo, "alimentoId", alimento(nombre), "equivalentes", equivalentes);
    }

    /** El lunes de plan_menu.png (la comida sin aguacate: aceites 0/2). */
    private List<Map<String, Object>> lunes() {
        return List.of(
                elemento(1, "DESAYUNO", "Huevo entero", 1), elemento(1, "DESAYUNO", "Tortilla de maíz", 2),
                elemento(1, "DESAYUNO", "Jitomate", 1), elemento(1, "DESAYUNO", "Papaya picada", 1),
                elemento(1, "DESAYUNO", "Aceite vegetal", 1), elemento(1, "DESAYUNO", "Leche descremada", 1),
                elemento(1, "COLACION_MATUTINA", "Manzana", 1), elemento(1, "COLACION_MATUTINA", "Almendras", 1),
                elemento(1, "COMIDA", "Pechuga de pollo sin piel", 2), elemento(1, "COMIDA", "Frijoles cocidos", 1),
                elemento(1, "COMIDA", "Tortilla de maíz", 3), elemento(1, "COMIDA", "Brócoli cocido", 2));
    }

    private static String tiempo(int dia, String codigo, String campo) {
        return "$.tiempos[?(@.diaSemana == " + dia + " && @.tiempoComida == '" + codigo + "')]." + campo;
    }

    @Test
    void deberiaGuardarElLunesYCalcularLosContadoresDeLaPantalla() throws Exception {
        Sesion sesion = api.registrar("Menú lunes");
        Long plan = planDeAna(sesion, crearAna(sesion));

        enviar(put("/api/planes/" + plan + "/menu"), sesion, Map.of("elementos", lunes()))
                .andExpect(status().isOk())
                // Desayuno: todos los contadores completos
                .andExpect(jsonPath(tiempo(1, "DESAYUNO", "contadores[?(@.usados != @.distribuidos)]")).isEmpty())
                .andExpect(jsonPath(tiempo(1, "DESAYUNO", "contadores.length()")).value(6))
                .andExpect(jsonPath(tiempo(1, "DESAYUNO", "alimentos.length()")).value(6))
                // Comida: aceites 0/2
                .andExpect(jsonPath(tiempo(1, "COMIDA", "contadores[?(@.subgrupo == 'Aceites y grasas sin proteína')].usados")).value(0))
                .andExpect(jsonPath(tiempo(1, "COMIDA", "contadores[?(@.subgrupo == 'Aceites y grasas sin proteína')].distribuidos")).value(2.0))
                .andExpect(jsonPath(tiempo(1, "COMIDA", "contadores[?(@.subgrupo == 'Cereales sin grasa')].usados")).value(3.0))
                // Colación vespertina: sin alimentos pero con lo distribuido
                .andExpect(jsonPath(tiempo(1, "COLACION_VESPERTINA", "alimentos")).value(org.hamcrest.Matchers.contains(org.hamcrest.Matchers.empty())))
                .andExpect(jsonPath(tiempo(1, "COLACION_VESPERTINA", "contadores[?(@.subgrupo == 'Leche descremada')].distribuidos")).value(0.5));
    }

    @Test
    void deberiaMultiplicarLaPorcionConFraccionesLegibles() throws Exception {
        Sesion sesion = api.registrar("Menú porciones");
        Long plan = planDeAna(sesion, crearAna(sesion));
        enviar(put("/api/planes/" + plan + "/menu"), sesion, Map.of("elementos", lunes())).andExpect(status().isOk());

        mockMvc.perform(ClienteApi.conSesion(get("/api/planes/" + plan + "/menu"), sesion))
                .andExpect(jsonPath(tiempo(1, "DESAYUNO", "alimentos[?(@.nombre == 'Tortilla de maíz')].porcion")).value("2 piezas"))
                .andExpect(jsonPath(tiempo(1, "COMIDA", "alimentos[?(@.nombre == 'Pechuga de pollo sin piel')].porcion")).value("60 g"))
                .andExpect(jsonPath(tiempo(1, "COMIDA", "alimentos[?(@.nombre == 'Frijoles cocidos')].porcion")).value("½ taza"))
                .andExpect(jsonPath(tiempo(1, "COLACION_MATUTINA", "alimentos[?(@.nombre == 'Almendras')].porcion")).value("10 piezas"));
    }

    @Test
    void deberiaAvisarLactosaYNuezParaAna() throws Exception {
        Sesion sesion = api.registrar("Menú alergias");
        Long plan = planDeAna(sesion, crearAna(sesion));
        enviar(put("/api/planes/" + plan + "/menu"), sesion, Map.of("elementos", lunes())).andExpect(status().isOk());

        mockMvc.perform(ClienteApi.conSesion(get("/api/planes/" + plan + "/menu"), sesion))
                .andExpect(jsonPath(tiempo(1, "DESAYUNO", "alimentos[?(@.nombre == 'Leche descremada')].avisos[0].sustancia")).value("Lactosa"))
                .andExpect(jsonPath(tiempo(1, "DESAYUNO", "alimentos[?(@.nombre == 'Leche descremada')].avisos[0].tipo")).value("INTOLERANCIA"))
                .andExpect(jsonPath(tiempo(1, "COLACION_MATUTINA", "alimentos[?(@.nombre == 'Almendras')].avisos[0].tipo")).value("ALERGIA"))
                .andExpect(jsonPath(tiempo(1, "DESAYUNO", "alimentos[?(@.nombre == 'Huevo entero')].avisos")).value(org.hamcrest.Matchers.contains(org.hamcrest.Matchers.empty())));
    }

    @Test
    void deberiaCopiarElLunesAMartesViernesYConservarLosAvisos() throws Exception {
        Sesion sesion = api.registrar("Menú copiar");
        Long plan = planDeAna(sesion, crearAna(sesion));
        enviar(put("/api/planes/" + plan + "/menu"), sesion, Map.of("elementos", lunes())).andExpect(status().isOk());
        // El miércoles ya tenía algo: la copia lo reemplaza.
        enviar(put("/api/planes/" + plan + "/menu"), sesion, Map.of("elementos", java.util.stream.Stream
                        .concat(lunes().stream(), java.util.stream.Stream.of(elemento(3, "CENA", "Atún en agua", 1))).toList()))
                .andExpect(status().isOk());

        enviar(post("/api/planes/" + plan + "/copiar-dia"), sesion, Map.of("origen", 1, "destinos", List.of(2, 3, 4, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath(tiempo(3, "DESAYUNO", "alimentos.length()")).value(6))
                .andExpect(jsonPath(tiempo(5, "COMIDA", "alimentos.length()")).value(4))
                .andExpect(jsonPath(tiempo(4, "DESAYUNO", "alimentos[?(@.nombre == 'Leche descremada')].avisos[0].sustancia")).value("Lactosa"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM menu_alimentos WHERE plan_id = ? AND dia_semana = 3 AND tiempo_comida = 'CENA'", Integer.class, plan))
                .isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM menu_alimentos WHERE plan_id = ?", Integer.class, plan)).isEqualTo(12 * 5);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM menu_alimentos WHERE plan_id = ? AND dia_semana IN (6, 7)", Integer.class, plan)).isZero();
    }

    @Test
    void deberiaSumarLosAlimentosRepetidosDelMismoDiaYTiempo() throws Exception {
        Sesion sesion = api.registrar("Menú sumar");
        Long plan = planDeAna(sesion, crearAna(sesion));

        enviar(put("/api/planes/" + plan + "/menu"), sesion, Map.of("elementos", List.of(
                        elemento(1, "COMIDA", "Tortilla de maíz", 1), elemento(1, "COMIDA", "Tortilla de maíz", 1.5))))
                .andExpect(status().isOk())
                .andExpect(jsonPath(tiempo(1, "COMIDA", "alimentos[0].equivalentes")).value(2.5))
                .andExpect(jsonPath(tiempo(1, "COMIDA", "alimentos[0].porcion")).value("2 ½ piezas"));
    }

    @Test
    void reemplazarElMenuDeberiaBorrarElAnterior() throws Exception {
        Sesion sesion = api.registrar("Menú reemplazo");
        Long plan = planDeAna(sesion, crearAna(sesion));
        enviar(put("/api/planes/" + plan + "/menu"), sesion, Map.of("elementos", lunes())).andExpect(status().isOk());

        enviar(put("/api/planes/" + plan + "/menu"), sesion, Map.of("elementos", List.of(elemento(2, "CENA", "Atún en agua", 1))))
                .andExpect(status().isOk());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM menu_alimentos WHERE plan_id = ?", Integer.class, plan)).isEqualTo(1);
    }

    @Test
    void deberiaRechazarMenusInvalidosConUn400() throws Exception {
        Sesion sesion = api.registrar("Menú validación");
        Long plan = planDeAna(sesion, crearAna(sesion));
        Map<String, Object> diaCero = new HashMap<>(elemento(1, "COMIDA", "Manzana", 1));
        diaCero.put("diaSemana", 0);
        Map<String, Object> diaOcho = new HashMap<>(diaCero);
        diaOcho.put("diaSemana", 8);
        Map<String, Object> tercio = new HashMap<>(elemento(1, "COMIDA", "Manzana", 1));
        tercio.put("equivalentes", 1.3);
        Map<String, Object> cero = new HashMap<>(tercio);
        cero.put("equivalentes", 0);
        Map<String, Object> sinAlimento = new HashMap<>(tercio);
        sinAlimento.put("equivalentes", 1);
        sinAlimento.put("alimentoId", 99_999_999L);
        Map<String, Object> tiempoMalo = new HashMap<>(tercio);
        tiempoMalo.put("equivalentes", 1);
        tiempoMalo.put("tiempoComida", "MEDIANOCHE");

        for (Map<String, Object> malo : List.of(diaCero, diaOcho, tercio, cero, sinAlimento, tiempoMalo)) {
            enviar(put("/api/planes/" + plan + "/menu"), sesion, Map.of("elementos", List.of(malo))).andExpect(status().isBadRequest());
        }
        Long inactivo = alimento("Manzana");
        jdbc.update("UPDATE alimentos SET activo = false WHERE id = ?", inactivo);
        try {
            enviar(put("/api/planes/" + plan + "/menu"), sesion, Map.of("elementos", List.of(elemento(1, "COMIDA", "Manzana", 1))))
                    .andExpect(status().isBadRequest());
        } finally {
            jdbc.update("UPDATE alimentos SET activo = true WHERE id = ?", inactivo);
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM menu_alimentos WHERE plan_id = ?", Integer.class, plan)).isZero();
    }

    @Test
    void unAlimentoDeOtroConsultorioNoSePuedeUsarEnElMenu() throws Exception {
        Sesion a = api.registrar("Menú ajeno A");
        Sesion b = api.registrar("Menú ajeno B");
        Long plan = planDeAna(a, crearAna(a));
        Long ajeno = jdbc.queryForObject(
                "INSERT INTO alimentos (subgrupo_id, nombre, cantidad, unidad_id, consultorio_id, fuente) "
                        + "SELECT s.id, 'Guanábana ajena', 1, u.id, ?, 'PROPIO' FROM subgrupos_alimento s, unidades_medida u "
                        + "WHERE s.nombre = 'Frutas' AND u.nombre = 'pieza' RETURNING id",
                Long.class, b.consultorioId());

        enviar(put("/api/planes/" + plan + "/menu"), a, Map.of("elementos", List.of(Map.of(
                        "diaSemana", 1, "tiempoComida", "COMIDA", "alimentoId", ajeno, "equivalentes", 1))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unAlimentoDesactivadoDespuesDeAgregarseSigueMostrandoseYEditandoseElMenu() throws Exception {
        Sesion sesion = api.registrar("Menú desactivado");
        Long plan = planDeAna(sesion, crearAna(sesion));
        enviar(put("/api/planes/" + plan + "/menu"), sesion, Map.of("elementos", List.of(elemento(1, "COMIDA", "Frijoles cocidos", 1))))
                .andExpect(status().isOk());
        Long id = alimento("Frijoles cocidos");
        jdbc.update("UPDATE alimentos SET activo = false WHERE id = ?", id);
        try {
            enviar(put("/api/planes/" + plan + "/menu"), sesion, Map.of("elementos", List.of(
                            elemento(1, "COMIDA", "Frijoles cocidos", 2), elemento(1, "COMIDA", "Tortilla de maíz", 1))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath(tiempo(1, "COMIDA", "alimentos[?(@.nombre == 'Frijoles cocidos')].activo")).value(false));
        } finally {
            jdbc.update("UPDATE alimentos SET activo = true WHERE id = ?", id);
        }
    }

    @Test
    void validaElCopiadoDeDias() throws Exception {
        Sesion sesion = api.registrar("Menú copiar validación");
        Long plan = planDeAna(sesion, crearAna(sesion));

        enviar(post("/api/planes/" + plan + "/copiar-dia"), sesion, Map.of("origen", 1, "destinos", List.of(1, 2))).andExpect(status().isBadRequest());
        enviar(post("/api/planes/" + plan + "/copiar-dia"), sesion, Map.of("origen", 9, "destinos", List.of(2))).andExpect(status().isBadRequest());
        enviar(post("/api/planes/" + plan + "/copiar-dia"), sesion, Map.of("origen", 1, "destinos", List.of(8))).andExpect(status().isBadRequest());
        enviar(post("/api/planes/" + plan + "/copiar-dia"), sesion, Map.of("origen", 1, "destinos", List.of())).andExpect(status().isBadRequest());
    }

    @Test
    void unPlanActivoNoSeEditaPeroSiSeConsultaSuMenu() throws Exception {
        Sesion sesion = api.registrar("Menú activo");
        Long plan = planDeAna(sesion, crearAna(sesion));
        enviar(put("/api/planes/" + plan + "/menu"), sesion, Map.of("elementos", lunes())).andExpect(status().isOk());
        enviar(post("/api/planes/" + plan + "/activar"), sesion, Map.of("desde", LocalDate.now(ZoneId.of("America/Mexico_City")).toString()))
                .andExpect(status().isOk());

        String mensaje = "El plan ya está activo; duplícalo para hacer cambios.";
        enviar(put("/api/planes/" + plan + "/menu"), sesion, Map.of("elementos", List.of())).andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value(mensaje));
        enviar(post("/api/planes/" + plan + "/copiar-dia"), sesion, Map.of("origen", 1, "destinos", List.of(2))).andExpect(status().isConflict());
        mockMvc.perform(ClienteApi.conSesion(get("/api/planes/" + plan + "/menu"), sesion)).andExpect(status().isOk());
    }

    @Test
    void unPlanDeOtroConsultorioResponde404() throws Exception {
        Sesion a = api.registrar("Menú aislamiento A");
        Sesion b = api.registrar("Menú aislamiento B");
        Long plan = planDeAna(a, crearAna(a));

        mockMvc.perform(ClienteApi.conSesion(get("/api/planes/" + plan + "/menu"), b)).andExpect(status().isNotFound());
        enviar(put("/api/planes/" + plan + "/menu"), b, Map.of("elementos", List.of())).andExpect(status().isNotFound());
        enviar(post("/api/planes/" + plan + "/copiar-dia"), b, Map.of("origen", 1, "destinos", List.of(2))).andExpect(status().isNotFound());
    }

    @Test
    void sinSesionResponde401() throws Exception {
        mockMvc.perform(get("/api/planes/1/menu")).andExpect(status().isUnauthorized());
    }
}
