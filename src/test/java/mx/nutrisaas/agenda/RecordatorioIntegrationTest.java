package mx.nutrisaas.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.UUID;
import mx.nutrisaas.agenda.service.RecordatorioService;
import mx.nutrisaas.shared.correo.MensajeCorreo;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.EnviadorCorreoDePrueba;
import mx.nutrisaas.support.PruebaDeIntegracion;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@PruebaDeIntegracion
class RecordatorioIntegrationTest {

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;
    private final RecordatorioService recordatorios;
    private final EnviadorCorreoDePrueba correo;

    @Autowired
    RecordatorioIntegrationTest(
            MockMvc mockMvc,
            ObjectMapper json,
            JdbcTemplate jdbc,
            RecordatorioService recordatorios,
            EnviadorCorreoDePrueba correo) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
        this.recordatorios = recordatorios;
        this.correo = correo;
    }

    @AfterEach
    void restablecerCorreo() {
        correo.restablecer();
    }

    private static Instant enHoras(long horas) {
        return Instant.now().plus(horas, ChronoUnit.HOURS).truncatedTo(ChronoUnit.MINUTES);
    }

    /** Crea un paciente con correo propio (el contenedor es compartido: cada prueba filtra por su correo). */
    private Long pacienteConCorreo(Sesion sesion, String nombre, String email) throws Exception {
        var resultado = mockMvc.perform(ClienteApi.conSesion(post("/api/pacientes"), sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of(
                                "nombre", nombre, "primerApellido", "Prueba", "fechaNacimiento", "1990-05-20",
                                "sexo", "F", "emailContacto", email, "consentimiento", true))))
                .andReturn();
        return ((Number) com.jayway.jsonpath.JsonPath.read(resultado.getResponse().getContentAsString(), "$.id")).longValue();
    }

    private Long citaEn(Sesion sesion, Long paciente, Instant inicio) throws Exception {
        return api.crearCita(sesion, paciente, inicio.toString(), inicio.plus(45, ChronoUnit.MINUTES).toString());
    }

    private static String correoUnico() {
        return "recordatorio-" + UUID.randomUUID() + "@prueba.mx";
    }

    private Instant marcaDeEnvio(Long citaId) {
        java.sql.Timestamp marca = jdbc.queryForObject(
                "SELECT recordatorio_enviado_en FROM citas WHERE id = ?", java.sql.Timestamp.class, citaId);
        return marca == null ? null : marca.toInstant();
    }

    @Test
    void deberiaEnviarElRecordatorioDeUnaCitaProximaYMarcarloEnLaMismaTransaccion() throws Exception {
        Sesion sesion = api.registrar("Consultorio Recordatorio");
        String email = correoUnico();
        Long paciente = pacienteConCorreo(sesion, "Ana", email);
        Long cita = citaEn(sesion, paciente, enHoras(3));

        recordatorios.enviarPendientes();

        List<MensajeCorreo> enviados = correo.enviadosA(email);
        assertThat(enviados).hasSize(1);
        assertThat(enviados.get(0).asunto()).startsWith("Recordatorio de tu cita de ");
        assertThat(enviados.get(0).nombreRemitente()).isEqualTo("Consultorio Recordatorio");
        assertThat(enviados.get(0).cuerpoHtml()).contains("Hola <b>Ana</b>", "Consultorio Recordatorio", "Laura Méndez");
        assertThat(marcaDeEnvio(cita)).isNotNull();
    }

    @Test
    void deberiaIncluirElSegundoApellidoDelNutriologoEnElCorreo() throws Exception {
        Sesion sesion = api.registrar("Nombre completo");
        jdbc.update("UPDATE nutriologos SET segundo_apellido = 'Torres' WHERE usuario_id = ?", sesion.usuarioId());
        String email = correoUnico();
        citaEn(sesion, pacienteConCorreo(sesion, "Ana", email), enHoras(3));

        recordatorios.enviarPendientes();

        assertThat(correo.enviadosA(email).get(0).cuerpoHtml()).contains("Laura Méndez Torres");
    }

    @Test
    void noDeberiaEnviarElMismoRecordatorioDosVeces() throws Exception {
        Sesion sesion = api.registrar("Una sola vez");
        String email = correoUnico();
        citaEn(sesion, pacienteConCorreo(sesion, "Ana", email), enHoras(3));

        recordatorios.enviarPendientes();
        recordatorios.enviarPendientes();
        recordatorios.enviarPendientes();

        assertThat(correo.enviadosA(email)).hasSize(1);
    }

    @Test
    void deberiaEnviarUnSoloCorreoAunqueLaTareaCorraDosVecesAlMismoTiempo() throws Exception {
        Sesion sesion = api.registrar("Tarea simultanea");
        String email = correoUnico();
        Long cita = citaEn(sesion, pacienteConCorreo(sesion, "Ana", email), enHoras(3));
        // El envío tarda: la segunda ejecución llega mientras la primera aún tiene bloqueada la fila.
        correo.simularRetraso(700);
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        CountDownLatch salida = new CountDownLatch(1);
        try {
            List<Future<Integer>> ejecuciones = List.of(
                    hilos.submit(() -> {
                        salida.await();
                        return recordatorios.enviarPendientes();
                    }),
                    hilos.submit(() -> {
                        salida.await();
                        return recordatorios.enviarPendientes();
                    }));
            salida.countDown();
            for (Future<Integer> ejecucion : ejecuciones) {
                ejecucion.get();
            }
        } finally {
            hilos.shutdownNow();
        }

        assertThat(correo.enviadosA(email)).hasSize(1);
        assertThat(marcaDeEnvio(cita)).isNotNull();
    }

    @Test
    void noDeberiaEnviarSiElPacienteNoTieneCorreoOLaCitaEstaFueraDeLaVentana() throws Exception {
        Sesion sesion = api.registrar("Sin envio");
        String email = correoUnico();
        Long sinCorreo = api.crearPaciente(sesion, "Sin", "Correo");
        Long conCorreo = pacienteConCorreo(sesion, "Ana", email);
        Long sinCorreoCita = citaEn(sesion, sinCorreo, enHoras(3));
        Long muyLejana = citaEn(sesion, conCorreo, enHoras(30));
        Long pasada = citaEn(sesion, conCorreo, enHoras(-2));

        recordatorios.enviarPendientes();

        assertThat(correo.enviadosA(email)).isEmpty();
        assertThat(marcaDeEnvio(sinCorreoCita)).isNull();
        assertThat(marcaDeEnvio(muyLejana)).isNull();
        assertThat(marcaDeEnvio(pasada)).isNull();
    }

    @Test
    void noDeberiaEnviarSiLaCitaEstaCanceladaAtendidaOElPacienteEstaDeBaja() throws Exception {
        Sesion sesion = api.registrar("Estados sin envio");
        String emailCancelada = correoUnico();
        String emailBaja = correoUnico();
        Long pacienteCancelada = pacienteConCorreo(sesion, "Cancelada", emailCancelada);
        Long pacienteBaja = pacienteConCorreo(sesion, "Baja", emailBaja);
        Long cancelada = citaEn(sesion, pacienteCancelada, enHoras(3));
        citaEn(sesion, pacienteBaja, enHoras(5));
        mockMvc.perform(ClienteApi.conSesion(patch("/api/citas/" + cancelada + "/estado"), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"CANCELADA\"}"));
        mockMvc.perform(ClienteApi.conSesion(delete("/api/pacientes/" + pacienteBaja), sesion));

        recordatorios.enviarPendientes();

        assertThat(correo.enviadosA(emailCancelada)).isEmpty();
        assertThat(correo.enviadosA(emailBaja)).isEmpty();
    }

    @Test
    void deberiaEnviarDeNuevoUnaCitaReprogramada() throws Exception {
        Sesion sesion = api.registrar("Reprogramada");
        String email = correoUnico();
        Long cita = citaEn(sesion, pacienteConCorreo(sesion, "Ana", email), enHoras(3));
        recordatorios.enviarPendientes();
        assertThat(correo.enviadosA(email)).hasSize(1);

        Instant nuevoInicio = enHoras(6);
        mockMvc.perform(ClienteApi.conSesion(put("/api/citas/" + cita), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(Map.of("inicio", nuevoInicio.toString(), "fin", nuevoInicio.plus(45, ChronoUnit.MINUTES).toString()))));
        assertThat(marcaDeEnvio(cita)).isNull();
        recordatorios.enviarPendientes();

        assertThat(correo.enviadosA(email)).hasSize(2);
    }

    @Test
    void deberiaReintentarEnLaSiguienteEjecucionSiElServidorDeCorreoFalla() throws Exception {
        Sesion sesion = api.registrar("Falla de correo");
        String email = correoUnico();
        Long cita = citaEn(sesion, pacienteConCorreo(sesion, "Ana", email), enHoras(3));

        correo.simularFalla(true);
        recordatorios.enviarPendientes();
        assertThat(correo.enviadosA(email)).isEmpty();
        assertThat(marcaDeEnvio(cita)).isNull();

        correo.simularFalla(false);
        recordatorios.enviarPendientes();
        assertThat(correo.enviadosA(email)).hasSize(1);
        assertThat(marcaDeEnvio(cita)).isNotNull();
    }

    @Test
    void laApiIndicaQueElRecordatorioYaSeEnvio() throws Exception {
        Sesion sesion = api.registrar("Indicador de envio");
        Long cita = citaEn(sesion, pacienteConCorreo(sesion, "Ana", correoUnico()), enHoras(3));
        recordatorios.enviarPendientes();

        mockMvc.perform(ClienteApi.conSesion(get("/api/citas?desde=" + enHoras(-1) + "&hasta=" + enHoras(24)), sesion))
                .andExpect(jsonPath("$[?(@.id == " + cita + ")].recordatorioEnviado").value(true));
    }
}
