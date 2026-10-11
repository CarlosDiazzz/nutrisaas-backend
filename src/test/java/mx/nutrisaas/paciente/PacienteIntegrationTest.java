package mx.nutrisaas.paciente;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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

@PruebaDeIntegracion
class PacienteIntegrationTest {

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;

    @Autowired
    PacienteIntegrationTest(MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
    }

    private Map<String, Object> datosDePaciente() {
        Map<String, Object> datos = new HashMap<>();
        datos.put("nombre", "Jorge");
        datos.put("primerApellido", "Santiago");
        datos.put("segundoApellido", "Cruz");
        datos.put("fechaNacimiento", "1984-06-12");
        datos.put("sexo", "M");
        datos.put("telefono", "9512345678");
        datos.put("emailContacto", "Jorge.Santiago@Correo.com");
        datos.put("consentimiento", true);
        return datos;
    }

    private ResultActions crear(Sesion sesion, Map<String, Object> datos) throws Exception {
        return mockMvc.perform(ClienteApi.conSesion(post("/api/pacientes"), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(datos)));
    }

    private ResultActions listar(Sesion sesion, String parametros) throws Exception {
        return mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes" + parametros), sesion));
    }

    @Test
    void deberiaCrearPacienteConExpedienteVacioYConsentimientoEnUnaTransaccion() throws Exception {
        Sesion sesion = api.registrar("Alta");

        crear(sesion, datosDePaciente())
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("/api/pacientes/")))
                .andExpect(jsonPath("$.nombreCompleto").value("Jorge Santiago Cruz"))
                .andExpect(jsonPath("$.emailContacto").value("jorge.santiago@correo.com"))
                .andExpect(jsonPath("$.activo").value(true));

        Integer expedientes = jdbc.queryForObject(
                "SELECT count(*) FROM expedientes WHERE consultorio_id = ?", Integer.class, sesion.consultorioId());
        Integer consentimientos = jdbc.queryForObject(
                "SELECT count(*) FROM consentimientos_privacidad WHERE consultorio_id = ? AND medio = 'DIGITAL'",
                Integer.class, sesion.consultorioId());
        assertThat(expedientes).isEqualTo(1);
        assertThat(consentimientos).isEqualTo(1);
    }

    @Test
    void deberiaResponder400SiNoSeConfirmaElConsentimiento() throws Exception {
        Sesion sesion = api.registrar("Sin consentimiento");
        Map<String, Object> datos = datosDePaciente();
        datos.put("consentimiento", false);

        crear(sesion, datos)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("consentimiento"));

        Integer pacientes = jdbc.queryForObject(
                "SELECT count(*) FROM pacientes WHERE consultorio_id = ?", Integer.class, sesion.consultorioId());
        assertThat(pacientes).isZero();
    }

    @Test
    void deberiaResponder400CuandoElTelefonoNoTiene10Digitos() throws Exception {
        Sesion sesion = api.registrar("Telefono");
        Map<String, Object> datos = datosDePaciente();
        datos.put("telefono", "95123");

        crear(sesion, datos)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("telefono"))
                .andExpect(jsonPath("$.errores[0].mensaje").value("El teléfono debe tener 10 dígitos"));
    }

    @Test
    void deberiaResponder400CuandoFaltanLosCamposObligatorios() throws Exception {
        Sesion sesion = api.registrar("Obligatorios");

        crear(sesion, Map.of("consentimiento", true))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.length()").value(4));
    }

    @Test
    void deberiaCalcularLaEdadConLaFechaDeNacimiento() throws Exception {
        Sesion sesion = api.registrar("Edad");
        Map<String, Object> datos = datosDePaciente();
        datos.put("fechaNacimiento", LocalDate.now().minusYears(30).minusDays(2).toString());

        crear(sesion, datos).andExpect(status().isCreated()).andExpect(jsonPath("$.edad").value(30));
    }

    @Test
    void deberiaEditarLosDatosDelPaciente() throws Exception {
        Sesion sesion = api.registrar("Edicion");
        Long id = api.crearPaciente(sesion, "Ana", "López");
        Map<String, Object> cambios = datosDePaciente();
        cambios.remove("consentimiento");
        cambios.put("nombre", "Ana María");

        mockMvc.perform(ClienteApi.conSesion(put("/api/pacientes/" + id), sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(cambios)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Ana María"));

        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes/" + id), sesion))
                .andExpect(jsonPath("$.telefono").value("9512345678"));
    }

    @Test
    void deberiaDarDeBajaSinBorrarElRegistro() throws Exception {
        Sesion sesion = api.registrar("Baja");
        Long id = api.crearPaciente(sesion, "Sofía", "Martínez");

        mockMvc.perform(ClienteApi.conSesion(delete("/api/pacientes/" + id), sesion)).andExpect(status().isNoContent());

        listar(sesion, "").andExpect(jsonPath("$.totalElementos").value(0));
        listar(sesion, "?estado=BAJA")
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].activo").value(false));
        Integer filas = jdbc.queryForObject(
                "SELECT count(*) FROM pacientes WHERE id = ? AND fecha_baja IS NOT NULL", Integer.class, id);
        assertThat(filas).isEqualTo(1);
    }

    @Test
    void deberiaBuscarPorNombreOApellidosSinDistinguirMayusculas() throws Exception {
        Sesion sesion = api.registrar("Busqueda");
        api.crearPaciente(sesion, "Ana", "López");
        api.crearPaciente(sesion, "Jorge", "Santiago");
        api.crearPaciente(sesion, "María Fernanda", "Ortiz");

        listar(sesion, "?q=LÓPEZ").andExpect(jsonPath("$.totalElementos").value(1));
        listar(sesion, "?q=lópez").andExpect(jsonPath("$.totalElementos").value(1));
        listar(sesion, "?q=jor").andExpect(jsonPath("$.contenido[0].nombreCompleto").value("Jorge Santiago"));
        listar(sesion, "?q=fernanda ortiz").andExpect(jsonPath("$.totalElementos").value(1));
        listar(sesion, "?q=").andExpect(jsonPath("$.totalElementos").value(3));
    }

    @Test
    void noDeberiaTratarLosComodinesDeLikeComoComodines() throws Exception {
        Sesion sesion = api.registrar("Comodines");
        api.crearPaciente(sesion, "Ana", "López");

        listar(sesion, "?q=%25").andExpect(jsonPath("$.totalElementos").value(0));
        listar(sesion, "?q=_na").andExpect(jsonPath("$.totalElementos").value(0));
    }

    @Test
    void deberiaPaginarOrdenandoPorApellido() throws Exception {
        Sesion sesion = api.registrar("Paginacion");
        for (String apellido : new String[] {"Delta", "Alfa", "Charlie", "Bravo", "Echo"}) {
            api.crearPaciente(sesion, "Paciente", apellido);
        }

        listar(sesion, "?page=0&size=2")
                .andExpect(jsonPath("$.totalElementos").value(5))
                .andExpect(jsonPath("$.totalPaginas").value(3))
                .andExpect(jsonPath("$.contenido[0].nombreCompleto").value("Paciente Alfa"))
                .andExpect(jsonPath("$.contenido[1].nombreCompleto").value("Paciente Bravo"));
        listar(sesion, "?page=2&size=2")
                .andExpect(jsonPath("$.contenido.length()").value(1))
                .andExpect(jsonPath("$.contenido[0].nombreCompleto").value("Paciente Echo"));
    }

    @Test
    void deberiaResponder400CuandoElTamanoDePaginaEsInvalido() throws Exception {
        Sesion sesion = api.registrar("Tamano");

        listar(sesion, "?size=500").andExpect(status().isBadRequest());
        listar(sesion, "?page=-1").andExpect(status().isBadRequest());
    }

    @Test
    void deberiaMostrarLaFechaDeLaUltimaConsultaEnElListado() throws Exception {
        Sesion sesion = api.registrar("Ultima consulta");
        Long id = api.crearPaciente(sesion, "Ana", "López");
        listar(sesion, "").andExpect(jsonPath("$.contenido[0].ultimaConsulta").doesNotExist());

        mockMvc.perform(ClienteApi.conSesion(post("/api/pacientes/" + id + "/consultas"), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(Map.of("pesoKg", 68.5, "tallaCm", 162.0))));

        listar(sesion, "").andExpect(jsonPath("$.contenido[0].ultimaConsulta").isNotEmpty());
    }

    @Test
    void deberiaRegistrarLaAltaLaEdicionYLaBajaEnLaBitacoraSoloConIds() throws Exception {
        Sesion sesion = api.registrar("Bitacora pacientes");
        Long id = api.crearPaciente(sesion, "Ana", "López");
        Map<String, Object> cambios = datosDePaciente();
        cambios.remove("consentimiento");
        mockMvc.perform(ClienteApi.conSesion(put("/api/pacientes/" + id), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(cambios)));
        mockMvc.perform(ClienteApi.conSesion(delete("/api/pacientes/" + id), sesion));

        var acciones = jdbc.queryForList(
                "SELECT accion FROM bitacora_accesos WHERE usuario_id = ? AND recurso = 'PACIENTE' AND recurso_id = ?",
                String.class, sesion.usuarioId(), id);

        assertThat(acciones).containsExactlyInAnyOrder("CREAR_PACIENTE", "EDITAR_PACIENTE", "BAJA_PACIENTE");
    }

    @Test
    void noDeberiaPermitirElListadoSinSesion() throws Exception {
        mockMvc.perform(get("/api/pacientes")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/pacientes")).andExpect(status().isUnauthorized());
    }
}
