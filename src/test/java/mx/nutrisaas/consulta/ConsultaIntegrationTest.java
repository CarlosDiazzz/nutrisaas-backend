package mx.nutrisaas.consulta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

@PruebaDeIntegracion
class ConsultaIntegrationTest {

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;

    @Autowired
    ConsultaIntegrationTest(MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
    }

    private ResultActions registrar(Sesion sesion, Long pacienteId, Map<String, Object> datos) throws Exception {
        return mockMvc.perform(ClienteApi.conSesion(post("/api/pacientes/" + pacienteId + "/consultas"), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(datos)));
    }

    private Map<String, Object> consulta(double peso, double talla) {
        Map<String, Object> datos = new HashMap<>();
        datos.put("motivo", "Seguimiento");
        datos.put("notas", "Buena adherencia al plan.");
        datos.put("pesoKg", peso);
        datos.put("tallaCm", talla);
        datos.put("cinturaCm", 80.0);
        return datos;
    }

    @Test
    void deberiaRegistrarLaConsultaConSuMedicionYCalcularElImc() throws Exception {
        Sesion sesion = api.registrar("Consultas");
        Long id = api.crearPaciente(sesion, "Ana", "López");

        registrar(sesion, id, consulta(68.5, 162.0))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.medicion.imc").value(26.1))
                .andExpect(jsonPath("$.medicion.clasificacionImc.codigo").value("PREOBESIDAD"))
                .andExpect(jsonPath("$.medicion.clasificacionImc.etiqueta").value("Preobesidad"))
                .andExpect(jsonPath("$.nutriologoId").value(sesion.usuarioId()))
                .andExpect(jsonPath("$.motivo").value("Seguimiento"));
    }

    @Test
    void noDeberiaAlmacenarElImcEnLaBaseDeDatos() throws Exception {
        Integer columnas = jdbc.queryForObject(
                "SELECT count(*) FROM information_schema.columns WHERE table_name = 'mediciones' AND column_name ILIKE '%imc%'",
                Integer.class);

        assertThat(columnas).isZero();
    }

    @Test
    void deberiaListarElHistorialDeLaMasRecienteALaMasAntigua() throws Exception {
        Sesion sesion = api.registrar("Historial");
        Long id = api.crearPaciente(sesion, "Ana", "López");
        registrar(sesion, id, consulta(72.4, 162.0)).andExpect(status().isCreated());
        registrar(sesion, id, consulta(70.1, 162.0)).andExpect(status().isCreated());
        registrar(sesion, id, consulta(68.5, 162.0)).andExpect(status().isCreated());

        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes/" + id + "/consultas"), sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(3))
                .andExpect(jsonPath("$.contenido[0].medicion.pesoKg").value(68.5))
                .andExpect(jsonPath("$.contenido[2].medicion.pesoKg").value(72.4));
    }

    @Test
    void deberiaResponder400CuandoFaltanElPesoOLaTalla() throws Exception {
        Sesion sesion = api.registrar("Faltan medidas");
        Long id = api.crearPaciente(sesion, "Ana", "López");

        registrar(sesion, id, Map.of("motivo", "Seguimiento"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.length()").value(2));
    }

    @Test
    void deberiaResponder400CuandoLasMedidasEstanFueraDeRango() throws Exception {
        Sesion sesion = api.registrar("Fuera de rango");
        Long id = api.crearPaciente(sesion, "Ana", "López");

        registrar(sesion, id, consulta(500.0, 162.0)).andExpect(status().isBadRequest());
        registrar(sesion, id, consulta(70.0, 20.0)).andExpect(status().isBadRequest());
        registrar(sesion, id, consulta(0.0, 162.0)).andExpect(status().isBadRequest());
    }

    @Test
    void deberiaResponder422CuandoElPacienteEstaDadoDeBaja() throws Exception {
        Sesion sesion = api.registrar("Paciente de baja");
        Long id = api.crearPaciente(sesion, "Ana", "López");
        mockMvc.perform(ClienteApi.conSesion(delete("/api/pacientes/" + id), sesion));

        registrar(sesion, id, consulta(68.5, 162.0)).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void deberiaConservarElHistorialDeUnPacienteDadoDeBaja() throws Exception {
        Sesion sesion = api.registrar("Historial conservado");
        Long id = api.crearPaciente(sesion, "Ana", "López");
        registrar(sesion, id, consulta(68.5, 162.0)).andExpect(status().isCreated());
        mockMvc.perform(ClienteApi.conSesion(delete("/api/pacientes/" + id), sesion));

        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes/" + id + "/consultas"), sesion))
                .andExpect(jsonPath("$.totalElementos").value(1));
    }

    @Test
    void deberiaRegistrarLaConsultaEnLaBitacora() throws Exception {
        Sesion sesion = api.registrar("Bitacora consulta");
        Long id = api.crearPaciente(sesion, "Ana", "López");
        registrar(sesion, id, consulta(68.5, 162.0)).andExpect(status().isCreated());

        Integer registros = jdbc.queryForObject(
                "SELECT count(*) FROM bitacora_accesos WHERE accion = 'REGISTRAR_CONSULTA' AND resultado = 'EXITO' AND usuario_id = ? AND consultorio_id = ?",
                Integer.class, sesion.usuarioId(), sesion.consultorioId());
        assertThat(registros).isEqualTo(1);
    }
}
