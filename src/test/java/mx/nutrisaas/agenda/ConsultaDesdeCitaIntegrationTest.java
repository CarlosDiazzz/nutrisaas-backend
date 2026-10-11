package mx.nutrisaas.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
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

/** Al guardar una consulta con citaId, la consulta, la medición y el cambio de la cita a ATENDIDA son una sola transacción. */
@PruebaDeIntegracion
class ConsultaDesdeCitaIntegrationTest {

    private static final String INICIO = "2030-03-04T16:00:00Z";
    private static final String FIN = "2030-03-04T16:45:00Z";

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;

    @Autowired
    ConsultaDesdeCitaIntegrationTest(MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
    }

    private ResultActions registrarConsulta(Sesion sesion, Long pacienteId, Long citaId) throws Exception {
        Map<String, Object> datos = new HashMap<>(Map.of("pesoKg", 68.5, "tallaCm", 162.0, "motivo", "Seguimiento"));
        if (citaId != null) {
            datos.put("citaId", citaId);
        }
        return mockMvc.perform(ClienteApi.conSesion(post("/api/pacientes/" + pacienteId + "/consultas"), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(datos)));
    }

    private String estadoDe(Long citaId) {
        return jdbc.queryForObject("SELECT estado FROM citas WHERE id = ?", String.class, citaId);
    }

    @Test
    void deberiaCrearLaConsultaYDejarLaCitaAtendida() throws Exception {
        Sesion sesion = api.registrar("Consulta desde cita");
        Long paciente = api.crearPaciente(sesion, "Ana", "López");
        Long cita = api.crearCita(sesion, paciente, INICIO, FIN);

        registrarConsulta(sesion, paciente, cita)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.citaId").value(cita))
                .andExpect(jsonPath("$.medicion.imc").value(26.1));

        assertThat(estadoDe(cita)).isEqualTo("ATENDIDA");
        Integer mediciones = jdbc.queryForObject(
                "SELECT count(*) FROM mediciones m JOIN consultas c ON c.id = m.consulta_id WHERE c.cita_id = ?", Integer.class, cita);
        assertThat(mediciones).isEqualTo(1);
    }

    @Test
    void deberiaAtenderUnaCitaConfirmada() throws Exception {
        Sesion sesion = api.registrar("Cita confirmada");
        Long paciente = api.crearPaciente(sesion, "Ana", "López");
        Long cita = api.crearCita(sesion, paciente, INICIO, FIN);
        mockMvc.perform(ClienteApi.conSesion(patch("/api/citas/" + cita + "/estado"), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"CONFIRMADA\"}"));

        registrarConsulta(sesion, paciente, cita).andExpect(status().isCreated());

        assertThat(estadoDe(cita)).isEqualTo("ATENDIDA");
    }

    @Test
    void noDeberiaCrearUnaSegundaConsultaDeLaMismaCita() throws Exception {
        Sesion sesion = api.registrar("Cita atendida");
        Long paciente = api.crearPaciente(sesion, "Ana", "López");
        Long cita = api.crearCita(sesion, paciente, INICIO, FIN);
        registrarConsulta(sesion, paciente, cita).andExpect(status().isCreated());

        registrarConsulta(sesion, paciente, cita).andExpect(status().isConflict());

        Integer consultas = jdbc.queryForObject("SELECT count(*) FROM consultas WHERE cita_id = ?", Integer.class, cita);
        assertThat(consultas).isEqualTo(1);
    }

    @Test
    void noDeberiaCrearNadaSiLaCitaEstaCancelada() throws Exception {
        Sesion sesion = api.registrar("Cita cancelada");
        Long paciente = api.crearPaciente(sesion, "Ana", "López");
        Long cita = api.crearCita(sesion, paciente, INICIO, FIN);
        mockMvc.perform(ClienteApi.conSesion(patch("/api/citas/" + cita + "/estado"), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"CANCELADA\"}"));

        registrarConsulta(sesion, paciente, cita).andExpect(status().isConflict());

        Integer consultas = jdbc.queryForObject(
                "SELECT count(*) FROM consultas WHERE paciente_id = ?", Integer.class, paciente);
        assertThat(consultas).isZero();
        assertThat(estadoDe(cita)).isEqualTo("CANCELADA");
    }

    @Test
    void deberiaResponder422SiLaCitaEsDeOtroPacienteYNoCambiarNada() throws Exception {
        Sesion sesion = api.registrar("Cita de otro paciente");
        Long ana = api.crearPaciente(sesion, "Ana", "López");
        Long jorge = api.crearPaciente(sesion, "Jorge", "Santiago");
        Long citaDeAna = api.crearCita(sesion, ana, INICIO, FIN);

        registrarConsulta(sesion, jorge, citaDeAna).andExpect(status().isUnprocessableEntity());

        assertThat(estadoDe(citaDeAna)).isEqualTo("PROGRAMADA");
    }

    @Test
    void deberiaResponder404SiLaCitaEsDeOtroConsultorio() throws Exception {
        Sesion a = api.registrar("Cita ajena A");
        Sesion b = api.registrar("Cita ajena B");
        Long pacienteDeA = api.crearPaciente(a, "Ana", "López");
        Long pacienteDeB = api.crearPaciente(b, "Jorge", "Santiago");
        Long citaDeB = api.crearCita(b, pacienteDeB, INICIO, FIN);

        registrarConsulta(a, pacienteDeA, citaDeB).andExpect(status().isNotFound());

        assertThat(estadoDe(citaDeB)).isEqualTo("PROGRAMADA");
    }

    @Test
    void unaConsultaSinCitaNoTocaLaAgenda() throws Exception {
        Sesion sesion = api.registrar("Consulta sin cita");
        Long paciente = api.crearPaciente(sesion, "Ana", "López");
        Long cita = api.crearCita(sesion, paciente, INICIO, FIN);

        registrarConsulta(sesion, paciente, null).andExpect(status().isCreated()).andExpect(jsonPath("$.citaId").doesNotExist());

        assertThat(estadoDe(cita)).isEqualTo("PROGRAMADA");
    }
}
