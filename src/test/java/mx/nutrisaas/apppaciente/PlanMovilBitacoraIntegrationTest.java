package mx.nutrisaas.apppaciente;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.ZoneId;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.ClientePaciente;
import mx.nutrisaas.support.ClientePaciente.SesionPaciente;
import mx.nutrisaas.support.EnviadorCorreoDePrueba;
import mx.nutrisaas.support.PlanDeAna;
import mx.nutrisaas.support.PruebaDeIntegracion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Con el reloj real: la bitácora fecha sus registros con el reloj de la base de datos. */
@PruebaDeIntegracion
class PlanMovilBitacoraIntegrationTest {

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;
    private final ClientePaciente cliente;
    private final PlanDeAna planDeAna;

    @Autowired
    PlanMovilBitacoraIntegrationTest(MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc, EnviadorCorreoDePrueba correo) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
        this.cliente = new ClientePaciente(mockMvc, json, correo);
        this.planDeAna = new PlanDeAna(mockMvc, json, jdbc);
    }

    private int consultasRegistradas(Long usuarioId) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM bitacora_accesos WHERE usuario_id = ? AND accion = 'CONSULTAR_PLAN_MOVIL'", Integer.class, usuarioId);
    }

    private Long usuarioDe(Long pacienteId) {
        return jdbc.queryForObject("SELECT usuario_id FROM pacientes WHERE id = ?", Long.class, pacienteId);
    }

    @Test
    void consultarElPlanVariasVecesEnUnDiaDeberiaRegistrarseUnaSolaVez() throws Exception {
        Sesion nutriologo = api.registrar("Plan móvil bitácora");
        Long ana = api.crearPaciente(nutriologo, "Ana", "López", "1995-04-10");
        jdbc.update("INSERT INTO consultas (consultorio_id, paciente_id, nutriologo_id) VALUES (?, ?, ?)",
                nutriologo.consultorioId(), ana, nutriologo.usuarioId());
        Long consulta = jdbc.queryForObject("SELECT max(id) FROM consultas WHERE paciente_id = ?", Long.class, ana);
        jdbc.update("INSERT INTO mediciones (consulta_id, consultorio_id, peso_kg, talla_cm) VALUES (?, ?, 68.5, 162)",
                consulta, nutriologo.consultorioId());
        planDeAna.crearVigente(nutriologo, ana, "Plan de hoy", LocalDate.now(ZoneId.of("America/Mexico_City")).toString(), null);
        SesionPaciente sesion = cliente.activar(nutriologo, ana);
        Long usuario = usuarioDe(ana);

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(ClientePaciente.conSesion(get("/api/paciente/plan"), sesion)).andExpect(status().isOk());
        }

        assertThat(consultasRegistradas(usuario)).isEqualTo(1);
        // El registro lleva identificadores, no datos del paciente.
        assertThat(jdbc.queryForObject(
                        "SELECT recurso || ':' || resultado FROM bitacora_accesos WHERE usuario_id = ? AND accion = 'CONSULTAR_PLAN_MOVIL'",
                        String.class, usuario))
                .isEqualTo("PLAN:EXITO");
    }

    @Test
    void sinPlanVigenteNoDeberiaRegistrarseLaConsulta() throws Exception {
        Sesion nutriologo = api.registrar("Plan móvil bitácora vacía");
        Long jorge = api.crearPaciente(nutriologo, "Jorge", "Santiago", "1990-05-20");
        SesionPaciente sesion = cliente.activar(nutriologo, jorge);

        mockMvc.perform(ClientePaciente.conSesion(get("/api/paciente/plan"), sesion)).andExpect(status().isOk());

        assertThat(consultasRegistradas(usuarioDe(jorge))).isZero();
    }
}
