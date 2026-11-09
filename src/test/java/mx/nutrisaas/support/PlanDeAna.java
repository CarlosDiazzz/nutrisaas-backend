package mx.nutrisaas.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import mx.nutrisaas.support.ClienteApi.Sesion;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * El plan de Ana López Ruiz de los valores de prueba: 1,600 kcal con la distribución de la pantalla (desayuno
 * 440, colación matutina 130, comida 550, vespertina 117.5 y cena 370) y menú el lunes y el martes.
 */
public class PlanDeAna {

    private final MockMvc mockMvc;
    private final ObjectMapper json;
    private final JdbcTemplate jdbc;

    public PlanDeAna(MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc) {
        this.mockMvc = mockMvc;
        this.json = json;
        this.jdbc = jdbc;
    }

    /** Crea el plan con su distribución y menú, y lo deja en borrador. Devuelve su id. */
    public Long crearBorrador(Sesion nutriologo, Long pacienteId, String nombre) throws Exception {
        String cuerpo = enviar(post("/api/pacientes/" + pacienteId + "/planes"), nutriologo, Map.of("nombre", nombre))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Long plan = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
        enviar(put("/api/planes/" + plan), nutriologo, Map.of(
                        "nombre", nombre, "formulaGeb", "MIFFLIN_ST_JEOR", "factorActividad", 1.55,
                        "kcalObjetivo", 1600, "proteinaPct", 20, "lipidosPct", 30))
                .andExpect(status().isOk());
        enviar(put("/api/planes/" + plan + "/distribucion"), nutriologo, Map.of("celdas", celdas())).andExpect(status().isOk());
        enviar(put("/api/planes/" + plan + "/menu"), nutriologo, Map.of("elementos", menu())).andExpect(status().isOk());
        return plan;
    }

    /** Lo activa desde {@code desde}; con {@code vigenteDesde} se adelanta la fecha por SQL (la activación no admite el pasado). */
    public Long crearVigente(Sesion nutriologo, Long pacienteId, String nombre, String desde, String vigenteDesde) throws Exception {
        Long plan = crearBorrador(nutriologo, pacienteId, nombre);
        enviar(post("/api/planes/" + plan + "/activar"), nutriologo, Map.of("desde", desde)).andExpect(status().isOk());
        if (vigenteDesde != null) {
            jdbc.update("UPDATE planes_alimentacion SET vigente_desde = ?::date WHERE id = ?", vigenteDesde, plan);
        }
        return plan;
    }

    private ResultActions enviar(MockHttpServletRequestBuilder peticion, Sesion sesion, Object cuerpo) throws Exception {
        return mockMvc.perform(ClienteApi.conSesion(peticion, sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(cuerpo)));
    }

    private short subgrupo(String nombre) {
        return jdbc.queryForObject("SELECT id FROM subgrupos_alimento WHERE nombre = ?", Short.class, nombre);
    }

    private Long alimento(String nombre) {
        return jdbc.queryForObject("SELECT id FROM alimentos WHERE nombre = ? AND consultorio_id IS NULL", Long.class, nombre);
    }

    private List<Map<String, Object>> celdas() {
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
        return celdas;
    }

    private Map<String, Object> elemento(int dia, String tiempo, String alimento, double equivalentes) {
        return Map.of("diaSemana", dia, "tiempoComida", tiempo, "alimentoId", alimento(alimento), "equivalentes", equivalentes);
    }

    private List<Map<String, Object>> menu() {
        return List.of(
                elemento(1, "DESAYUNO", "Huevo entero", 1),
                elemento(1, "DESAYUNO", "Tortilla de maíz", 2),
                elemento(1, "DESAYUNO", "Jitomate", 1),
                elemento(1, "DESAYUNO", "Leche descremada", 1),
                elemento(1, "COLACION_MATUTINA", "Manzana", 1),
                elemento(1, "COLACION_MATUTINA", "Almendras", 1),
                elemento(2, "COMIDA", "Frijoles cocidos", 1));
    }
}
