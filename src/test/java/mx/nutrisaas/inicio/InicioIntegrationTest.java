package mx.nutrisaas.inicio;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.PruebaDeIntegracion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@PruebaDeIntegracion
class InicioIntegrationTest {

    private static final ZoneId ZONA = ZoneId.of("America/Mexico_City");

    private final MockMvc mockMvc;
    private final ClienteApi api;

    @Autowired
    InicioIntegrationTest(MockMvc mockMvc, ObjectMapper json) {
        this.mockMvc = mockMvc;
        this.api = new ClienteApi(mockMvc, json);
    }

    private static String hoyA(int hora, int minuto) {
        return LocalDate.now(ZONA).atTime(hora, minuto).atZone(ZONA).toInstant().toString();
    }

    @Test
    void deberiaResumirElDiaConIndicadoresYCitasDelNutriologo() throws Exception {
        Sesion sesion = api.registrar("Resumen");
        Long ana = api.crearPaciente(sesion, "Ana", "López");
        Long jorge = api.crearPaciente(sesion, "Jorge", "Santiago");
        Long sofia = api.crearPaciente(sesion, "Sofía", "Martínez");
        api.crearCita(sesion, ana, hoyA(9, 0), hoyA(9, 45));
        api.crearCita(sesion, jorge, hoyA(10, 0), hoyA(10, 45));
        Long cancelada = api.crearCita(sesion, sofia, hoyA(16, 0), hoyA(16, 45));
        mockMvc.perform(ClienteApi.conSesion(patch("/api/citas/" + cancelada + "/estado"), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"CANCELADA\"}"));
        mockMvc.perform(ClienteApi.conSesion(post("/api/pacientes/" + ana + "/consultas"), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(Map.of("pesoKg", 68.5, "tallaCm", 162.0))));

        mockMvc.perform(ClienteApi.conSesion(get("/api/inicio/resumen"), sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Laura"))
                .andExpect(jsonPath("$.fecha").value(LocalDate.now(ZONA).toString()))
                .andExpect(jsonPath("$.citasDeHoy").value(2))
                .andExpect(jsonPath("$.pacientesActivos").value(3))
                .andExpect(jsonPath("$.consultasEsteMes").value(1))
                .andExpect(jsonPath("$.recordatoriosEnviadosHoy").value(0))
                .andExpect(jsonPath("$.citas.length()").value(3))
                .andExpect(jsonPath("$.citas[0].pacienteNombre").value("Ana López"))
                .andExpect(jsonPath("$.citas[2].estado").value("CANCELADA"));
    }

    @Test
    void noDeberiaContarNiMostrarDatosDeOtroConsultorio() throws Exception {
        Sesion a = api.registrar("Resumen A");
        Sesion b = api.registrar("Resumen B");
        Long pacienteDeB = api.crearPaciente(b, "Paciente", "Ajeno");
        api.crearCita(b, pacienteDeB, hoyA(9, 0), hoyA(9, 45));

        mockMvc.perform(ClienteApi.conSesion(get("/api/inicio/resumen"), a))
                .andExpect(jsonPath("$.citasDeHoy").value(0))
                .andExpect(jsonPath("$.pacientesActivos").value(0))
                .andExpect(jsonPath("$.citas.length()").value(0));
    }

    @Test
    void deberiaResponder401SinSesion() throws Exception {
        mockMvc.perform(get("/api/inicio/resumen")).andExpect(status().isUnauthorized());
    }
}
