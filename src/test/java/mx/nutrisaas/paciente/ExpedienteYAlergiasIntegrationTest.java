package mx.nutrisaas.paciente;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import java.util.Map;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.PruebaDeIntegracion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@PruebaDeIntegracion
class ExpedienteYAlergiasIntegrationTest {

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;

    @Autowired
    ExpedienteYAlergiasIntegrationTest(MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
    }

    @Test
    void deberiaListarElCatalogoDeNivelesDeActividadOrdenado() throws Exception {
        Sesion sesion = api.registrar("Catalogo");

        mockMvc.perform(ClienteApi.conSesion(get("/api/niveles-actividad"), sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].codigo").value("SEDENTARIO"))
                .andExpect(jsonPath("$[2].codigo").value("VIGOROSO"))
                .andExpect(jsonPath("$[0].factorSugerido").value(1.55));
    }

    @Test
    void deberiaDevolverUnExpedienteVacioAlCrearElPaciente() throws Exception {
        Sesion sesion = api.registrar("Expediente vacio");
        Long id = api.crearPaciente(sesion, "Ana", "López");

        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes/" + id + "/expediente"), sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nivelActividad").doesNotExist())
                .andExpect(jsonPath("$.objetivo").doesNotExist());
    }

    @Test
    void deberiaActualizarElExpedienteYDevolverLaDescripcionDelNivel() throws Exception {
        Sesion sesion = api.registrar("Expediente");
        Long id = api.crearPaciente(sesion, "Ana", "López");

        mockMvc.perform(ClienteApi.conSesion(put("/api/pacientes/" + id + "/expediente"), sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of(
                                "antecedentesHeredofamiliares", "Madre con diabetes tipo 2.",
                                "habitosAlimentarios", "Omite el desayuno.",
                                "nivelActividad", "SEDENTARIO",
                                "objetivo", "Reducir 5 kg"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nivelActividadDescripcion").value("Sedentario o actividad ligera (PAL 1.40–1.69)"));

        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes/" + id + "/expediente"), sesion))
                .andExpect(jsonPath("$.antecedentesHeredofamiliares").value("Madre con diabetes tipo 2."))
                .andExpect(jsonPath("$.objetivo").value("Reducir 5 kg"));
    }

    @Test
    void deberiaResponder422CuandoElNivelDeActividadNoExiste() throws Exception {
        Sesion sesion = api.registrar("Nivel invalido");
        Long id = api.crearPaciente(sesion, "Ana", "López");

        mockMvc.perform(ClienteApi.conSesion(put("/api/pacientes/" + id + "/expediente"), sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nivelActividad\":\"INEXISTENTE\"}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void deberiaRegistrarLaConsultaDelExpedienteEnLaBitacora() throws Exception {
        Sesion sesion = api.registrar("Bitacora expediente");
        Long id = api.crearPaciente(sesion, "Ana", "López");

        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes/" + id + "/expediente"), sesion));

        Integer registros = jdbc.queryForObject(
                "SELECT count(*) FROM bitacora_accesos WHERE accion = 'CONSULTAR_EXPEDIENTE' AND resultado = 'EXITO' AND usuario_id = ? AND recurso_id = ?",
                Integer.class, sesion.usuarioId(), id);
        assertThat(registros).isEqualTo(1);
    }

    @Test
    void deberiaAgregarListarYQuitarAlergias() throws Exception {
        Sesion sesion = api.registrar("Alergias");
        Long id = api.crearPaciente(sesion, "Ana", "López");
        String ruta = "/api/pacientes/" + id + "/alergias";

        String respuesta = mockMvc.perform(ClienteApi.conSesion(post(ruta), sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sustancia\":\"Nuez\",\"tipo\":\"ALERGIA\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        mockMvc.perform(ClienteApi.conSesion(post(ruta), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"sustancia\":\"Lactosa\",\"tipo\":\"INTOLERANCIA\"}"));

        mockMvc.perform(ClienteApi.conSesion(get(ruta), sesion))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].sustancia").value("Lactosa"))
                .andExpect(jsonPath("$[1].tipo").value("ALERGIA"));

        Number alergiaId = JsonPath.read(respuesta, "$.id");
        mockMvc.perform(ClienteApi.conSesion(delete(ruta + "/" + alergiaId), sesion)).andExpect(status().isNoContent());
        mockMvc.perform(ClienteApi.conSesion(get(ruta), sesion)).andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(ClienteApi.conSesion(delete(ruta + "/" + alergiaId), sesion)).andExpect(status().isNotFound());
    }

    @Test
    void deberiaResponder409AlRepetirUnaSustanciaSinDistinguirMayusculas() throws Exception {
        Sesion sesion = api.registrar("Alergia repetida");
        Long id = api.crearPaciente(sesion, "Ana", "López");
        String ruta = "/api/pacientes/" + id + "/alergias";
        mockMvc.perform(ClienteApi.conSesion(post(ruta), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"sustancia\":\"Nuez\",\"tipo\":\"ALERGIA\"}"));

        mockMvc.perform(ClienteApi.conSesion(post(ruta), sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sustancia\":\"nuez\",\"tipo\":\"INTOLERANCIA\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Esa sustancia ya está registrada para el paciente."));
    }

    @Test
    void deberiaResponder400CuandoElTipoDeAlergiaNoEsValido() throws Exception {
        Sesion sesion = api.registrar("Tipo invalido");
        Long id = api.crearPaciente(sesion, "Ana", "López");

        mockMvc.perform(ClienteApi.conSesion(post("/api/pacientes/" + id + "/alergias"), sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sustancia\":\"Nuez\",\"tipo\":\"OTRO\"}"))
                .andExpect(status().isBadRequest());
    }
}
