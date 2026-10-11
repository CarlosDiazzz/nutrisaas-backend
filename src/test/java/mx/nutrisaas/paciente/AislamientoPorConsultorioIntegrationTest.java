package mx.nutrisaas.paciente;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.PruebaDeIntegracion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Con dos consultorios A y B, el nutriólogo de A nunca puede ver ni modificar a un paciente de B:
 * todo responde 404, como si no existiera.
 */
@PruebaDeIntegracion
class AislamientoPorConsultorioIntegrationTest {

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;

    private Sesion nutriologoA;
    private Sesion nutriologoB;
    private Long pacienteDeB;
    private String rutaDelPacienteDeB;

    @Autowired
    AislamientoPorConsultorioIntegrationTest(MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
    }

    @BeforeEach
    void prepararDosConsultorios() throws Exception {
        nutriologoA = api.registrar("Consultorio A");
        nutriologoB = api.registrar("Consultorio B");
        pacienteDeB = api.crearPaciente(nutriologoB, "Paciente", "Privado");
        rutaDelPacienteDeB = "/api/pacientes/" + pacienteDeB;
    }

    private MockHttpServletRequestBuilder comoA(MockHttpServletRequestBuilder peticion) {
        return ClienteApi.conSesion(peticion, nutriologoA).contentType(MediaType.APPLICATION_JSON);
    }

    @Test
    void deberiaResponder404AlConsultarUnPacienteDeOtroConsultorio() throws Exception {
        mockMvc.perform(comoA(get(rutaDelPacienteDeB))).andExpect(status().isNotFound());
    }

    @Test
    void deberiaResponder404AlEditarUnPacienteDeOtroConsultorioYNoCambiarSusDatos() throws Exception {
        mockMvc.perform(comoA(put(rutaDelPacienteDeB))
                        .content(api.aJson(Map.of(
                                "nombre", "Hackeado", "primerApellido", "X",
                                "fechaNacimiento", "1990-01-01", "sexo", "F"))))
                .andExpect(status().isNotFound());

        mockMvc.perform(ClienteApi.conSesion(get(rutaDelPacienteDeB), nutriologoB))
                .andExpect(jsonPath("$.nombre").value("Paciente"));
    }

    @Test
    void deberiaResponder404AlDarDeBajaUnPacienteDeOtroConsultorioYMantenerloActivo() throws Exception {
        mockMvc.perform(comoA(delete(rutaDelPacienteDeB))).andExpect(status().isNotFound());

        mockMvc.perform(ClienteApi.conSesion(get(rutaDelPacienteDeB), nutriologoB))
                .andExpect(jsonPath("$.activo").value(true));
    }

    @Test
    void deberiaResponder404AlVerElExpedienteDeUnPacienteDeOtroConsultorio() throws Exception {
        mockMvc.perform(comoA(get(rutaDelPacienteDeB + "/expediente"))).andExpect(status().isNotFound());
        mockMvc.perform(comoA(put(rutaDelPacienteDeB + "/expediente")).content("{\"objetivo\":\"robado\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deberiaResponder404AlVerLasAlergiasDeUnPacienteDeOtroConsultorio() throws Exception {
        mockMvc.perform(comoA(get(rutaDelPacienteDeB + "/alergias"))).andExpect(status().isNotFound());
        mockMvc.perform(comoA(post(rutaDelPacienteDeB + "/alergias"))
                        .content("{\"sustancia\":\"Nuez\",\"tipo\":\"ALERGIA\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(comoA(delete(rutaDelPacienteDeB + "/alergias/1"))).andExpect(status().isNotFound());
    }

    @Test
    void deberiaResponder404AlRegistrarOVerConsultasDeUnPacienteDeOtroConsultorio() throws Exception {
        mockMvc.perform(comoA(get(rutaDelPacienteDeB + "/consultas"))).andExpect(status().isNotFound());
        mockMvc.perform(comoA(post(rutaDelPacienteDeB + "/consultas")).content("{\"pesoKg\":70,\"tallaCm\":170}"))
                .andExpect(status().isNotFound());

        Integer consultas = jdbc.queryForObject(
                "SELECT count(*) FROM consultas WHERE paciente_id = ?", Integer.class, pacienteDeB);
        assertThat(consultas).isZero();
    }

    @Test
    void noDeberiaMostrarAlPacienteDeBEnElListadoNiEnLasBusquedasDeA() throws Exception {
        mockMvc.perform(comoA(get("/api/pacientes"))).andExpect(jsonPath("$.totalElementos").value(0));
        mockMvc.perform(comoA(get("/api/pacientes?q=privado"))).andExpect(jsonPath("$.totalElementos").value(0));
        mockMvc.perform(comoA(get("/api/pacientes?estado=BAJA"))).andExpect(jsonPath("$.totalElementos").value(0));

        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes?q=privado"), nutriologoB))
                .andExpect(jsonPath("$.totalElementos").value(1));
    }

    @Test
    void deberiaRegistrarCadaIntentoComoAccesoDenegadoEnLaBitacoraDeA() throws Exception {
        mockMvc.perform(comoA(get(rutaDelPacienteDeB))).andExpect(status().isNotFound());
        mockMvc.perform(comoA(get(rutaDelPacienteDeB + "/expediente"))).andExpect(status().isNotFound());

        Integer denegados = jdbc.queryForObject(
                """
                SELECT count(*) FROM bitacora_accesos
                WHERE accion = 'ACCESO_DENEGADO' AND resultado = 'DENEGADO'
                  AND usuario_id = ? AND consultorio_id = ? AND recurso_id = ?
                """,
                Integer.class, nutriologoA.usuarioId(), nutriologoA.consultorioId(), pacienteDeB);
        assertThat(denegados).isEqualTo(2);
    }

    @Test
    void noDeberiaPermitirIndicarElConsultorioPorLaPeticion() throws Exception {
        // Aunque el cuerpo traiga consultorioId de B, el paciente se crea en el consultorio del JWT (A).
        mockMvc.perform(comoA(post("/api/pacientes"))
                        .content(api.aJson(Map.of(
                                "nombre", "Nueva", "primerApellido", "Persona", "fechaNacimiento", "1990-01-01",
                                "sexo", "F", "consentimiento", true, "consultorioId", nutriologoB.consultorioId()))))
                .andExpect(status().isCreated());

        Integer enB = jdbc.queryForObject(
                "SELECT count(*) FROM pacientes WHERE consultorio_id = ?", Integer.class, nutriologoB.consultorioId());
        Integer enA = jdbc.queryForObject(
                "SELECT count(*) FROM pacientes WHERE consultorio_id = ?", Integer.class, nutriologoA.consultorioId());
        assertThat(enB).isEqualTo(1);
        assertThat(enA).isEqualTo(1);
    }
}
