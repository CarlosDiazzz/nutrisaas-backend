package mx.nutrisaas.calculos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.HashMap;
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

/** Vista previa del requerimiento con los valores de Ana López Ruiz del contexto del Sprint 2. */
@PruebaDeIntegracion
class CalculoRequerimientoIntegrationTest {

    private static final String RUTA = "/api/calculos/requerimiento";

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;

    @Autowired
    CalculoRequerimientoIntegrationTest(MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
    }

    /** Ana: mujer de 31 años, sedentaria, con una consulta de 68.5 kg y 162.0 cm. */
    private Long crearAna(Sesion sesion) throws Exception {
        String nacimiento = LocalDate.now().minusYears(31).minusMonths(2).toString();
        Long id = api.crearPaciente(sesion, "Ana", "López", nacimiento);
        jdbc.update("UPDATE expedientes SET nivel_actividad = 'SEDENTARIO' WHERE paciente_id = ?", id);
        registrarConsulta(sesion, id, 68.5, 162.0).andExpect(status().isCreated());
        return id;
    }

    private ResultActions registrarConsulta(Sesion sesion, Long pacienteId, double peso, double talla) throws Exception {
        return mockMvc.perform(ClienteApi.conSesion(post("/api/pacientes/" + pacienteId + "/consultas"), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(Map.of("pesoKg", peso, "tallaCm", talla))));
    }

    private ResultActions calcular(Sesion sesion, Map<String, Object> cuerpo) throws Exception {
        return mockMvc.perform(ClienteApi.conSesion(post(RUTA), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(cuerpo)));
    }

    private Map<String, Object> peticion(Long pacienteId, Object... pares) {
        Map<String, Object> cuerpo = new HashMap<>();
        cuerpo.put("pacienteId", pacienteId);
        for (int i = 0; i < pares.length; i += 2) {
            cuerpo.put((String) pares[i], pares[i + 1]);
        }
        return cuerpo;
    }

    @Test
    void deberiaCalcularLosNumerosDeAna() throws Exception {
        Sesion sesion = api.registrar("Requerimiento Ana");
        Long ana = crearAna(sesion);

        calcular(sesion, peticion(ana, "kcalObjetivo", 1600, "proteinaPct", 20, "lipidosPct", 30))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.edadAnios").value(31))
                .andExpect(jsonPath("$.imc.valor").value(26.1))
                .andExpect(jsonPath("$.imc.clasificacion").value("PREOBESIDAD"))
                .andExpect(jsonPath("$.imc.etiqueta").value("Preobesidad"))
                .andExpect(jsonPath("$.imc.variante").value("aviso"))
                .andExpect(jsonPath("$.nivelActividad").value("SEDENTARIO"))
                .andExpect(jsonPath("$.nivelActividadDescripcion").value("Sedentario o actividad ligera (PAL 1.40–1.69)"))
                .andExpect(jsonPath("$.factorSugerido").value(1.55))
                .andExpect(jsonPath("$.factorActividad").value(1.55))
                .andExpect(jsonPath("$.formulaGeb").value("MIFFLIN_ST_JEOR"))
                .andExpect(jsonPath("$.geb").value(1381.5))
                .andExpect(jsonPath("$.get").value(2141.3))
                .andExpect(jsonPath("$.gebPorFormula.length()").value(3))
                .andExpect(jsonPath("$.gebPorFormula[?(@.codigo == 'MIFFLIN_ST_JEOR')].geb").value(1381.5))
                .andExpect(jsonPath("$.gebPorFormula[?(@.codigo == 'HARRIS_BENEDICT_REVISADA')].geb").value(1448.7))
                .andExpect(jsonPath("$.gebPorFormula[?(@.codigo == 'HARRIS_BENEDICT')].geb").value(1464.9))
                .andExpect(jsonPath("$.kcalObjetivo").value(1600))
                .andExpect(jsonPath("$.diferenciaKcal").value(-541.3))
                .andExpect(jsonPath("$.macros.proteina.gramos").value(80.0))
                .andExpect(jsonPath("$.macros.lipidos.gramos").value(53.3))
                .andExpect(jsonPath("$.macros.hidratos.porcentaje").value(50.0))
                .andExpect(jsonPath("$.macros.hidratos.gramos").value(200.0))
                .andExpect(jsonPath("$.macros.hidratos.kcal").value(800.0))
                .andExpect(jsonPath("$.macros.avisos").isEmpty());
    }

    @Test
    void deberiaUsarLaFormulaYElFactorElegidos() throws Exception {
        Sesion sesion = api.registrar("Requerimiento fórmula");
        Long ana = crearAna(sesion);

        calcular(sesion, peticion(ana, "formulaGeb", "HARRIS_BENEDICT", "factorActividad", 1.2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.formulaGeb").value("HARRIS_BENEDICT"))
                .andExpect(jsonPath("$.geb").value(1464.9))
                .andExpect(jsonPath("$.factorActividad").value(1.2))
                .andExpect(jsonPath("$.factorSugerido").value(1.55))
                .andExpect(jsonPath("$.get").value(1757.9))
                .andExpect(jsonPath("$.macros").doesNotExist())
                .andExpect(jsonPath("$.diferenciaKcal").doesNotExist());
    }

    @Test
    void deberiaUsarLaConsultaMasRecienteOLaIndicada() throws Exception {
        Sesion sesion = api.registrar("Requerimiento consultas");
        Long ana = crearAna(sesion);
        registrarConsulta(sesion, ana, 70.0, 162.0).andExpect(status().isCreated());
        Long primera = jdbc.queryForObject(
                "SELECT id FROM consultas WHERE paciente_id = ? ORDER BY fecha ASC LIMIT 1", Long.class, ana);

        calcular(sesion, peticion(ana)).andExpect(jsonPath("$.pesoKg").value(70.0));
        calcular(sesion, peticion(ana, "consultaId", primera))
                .andExpect(jsonPath("$.pesoKg").value(68.5))
                .andExpect(jsonPath("$.consultaId").value(primera))
                .andExpect(jsonPath("$.geb").value(1381.5));
    }

    @Test
    void unMacronutrienteFueraDelRangoDeberiaDarAvisoNoError() throws Exception {
        Sesion sesion = api.registrar("Requerimiento avisos");
        Long ana = crearAna(sesion);

        calcular(sesion, peticion(ana, "kcalObjetivo", 1600, "proteinaPct", 40, "lipidosPct", 15))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.macros.avisos.length()").value(2))
                .andExpect(jsonPath("$.macros.avisos[?(@.macronutriente == 'PROTEINA')].mensaje").isNotEmpty())
                .andExpect(jsonPath("$.macros.avisos[?(@.macronutriente == 'LIPIDOS')].mensaje").isNotEmpty());
    }

    @Test
    void deberiaRechazarConUn400LasReglasDuras() throws Exception {
        Sesion sesion = api.registrar("Requerimiento reglas");
        Long ana = crearAna(sesion);

        calcular(sesion, peticion(ana, "kcalObjetivo", 1600, "proteinaPct", 60, "lipidosPct", 40))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Proteínas y lípidos deben sumar menos de 100 %."));
        calcular(sesion, peticion(ana, "kcalObjetivo", 599, "proteinaPct", 20, "lipidosPct", 30)).andExpect(status().isBadRequest());
        calcular(sesion, peticion(ana, "kcalObjetivo", 6001, "proteinaPct", 20, "lipidosPct", 30)).andExpect(status().isBadRequest());
        calcular(sesion, peticion(ana, "factorActividad", 2.6)).andExpect(status().isBadRequest());
        calcular(sesion, peticion(ana, "factorActividad", 0.9)).andExpect(status().isBadRequest());
        calcular(sesion, peticion(ana, "formulaGeb", "INVENTADA")).andExpect(status().isBadRequest());
        calcular(sesion, peticion(ana, "kcalObjetivo", 1600, "proteinaPct", 20)).andExpect(status().isBadRequest());
        calcular(sesion, new HashMap<>()).andExpect(status().isBadRequest());
    }

    @Test
    void sinNivelDeActividadNiFactorDeberiaPedirElFactor() throws Exception {
        Sesion sesion = api.registrar("Requerimiento sin nivel");
        Long id = api.crearPaciente(sesion, "Beto", "Pérez", "1990-05-20");
        registrarConsulta(sesion, id, 80.0, 175.0).andExpect(status().isCreated());

        calcular(sesion, peticion(id)).andExpect(status().isBadRequest());
        calcular(sesion, peticion(id, "factorActividad", 1.4)).andExpect(status().isOk());
    }

    @Test
    void sinConsultasDeberiaResponder422() throws Exception {
        Sesion sesion = api.registrar("Requerimiento sin consultas");
        Long id = api.crearPaciente(sesion, "Carla", "Ruiz");

        calcular(sesion, peticion(id, "factorActividad", 1.4))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("El paciente no tiene mediciones registradas."));
    }

    @Test
    void unPacienteOUnaConsultaDeOtroConsultorioDeberianResponder404() throws Exception {
        Sesion a = api.registrar("Requerimiento aislamiento A");
        Sesion b = api.registrar("Requerimiento aislamiento B");
        Long anaDeA = crearAna(a);
        Long deB = crearAna(b);
        Long consultaDeB = jdbc.queryForObject("SELECT id FROM consultas WHERE paciente_id = ?", Long.class, deB);

        calcular(b, peticion(anaDeA)).andExpect(status().isNotFound());
        calcular(a, peticion(anaDeA, "consultaId", consultaDeB)).andExpect(status().isNotFound());
        calcular(a, peticion(9_999_999L)).andExpect(status().isNotFound());
    }

    @Test
    void noDeberiaRegistrarLaConsultaDelExpedienteEnLaBitacora() throws Exception {
        Sesion sesion = api.registrar("Requerimiento bitácora");
        Long ana = crearAna(sesion);

        calcular(sesion, peticion(ana)).andExpect(status().isOk());

        Integer consultas = jdbc.queryForObject(
                "SELECT count(*) FROM bitacora_accesos WHERE consultorio_id = ? AND accion = 'CONSULTAR_EXPEDIENTE'",
                Integer.class, sesion.consultorioId());
        assertThat(consultas).isZero();
    }

    @Test
    void sinSesionDeberiaResponder401() throws Exception {
        mockMvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON).content("{\"pacienteId\":1}"))
                .andExpect(status().isUnauthorized());
    }
}
