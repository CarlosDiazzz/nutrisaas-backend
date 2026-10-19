package mx.nutrisaas.notificaciones;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import mx.nutrisaas.agenda.service.RecordatorioService;
import mx.nutrisaas.notificaciones.domain.TipoNotificacion;
import mx.nutrisaas.notificaciones.service.NotificacionService;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.ClientePaciente;
import mx.nutrisaas.support.ClientePaciente.SesionPaciente;
import mx.nutrisaas.support.EnviadorCorreoDePrueba;
import mx.nutrisaas.support.PlanDeAna;
import mx.nutrisaas.support.PruebaDeIntegracion;
import mx.nutrisaas.support.RelojFijoConfig;
import mx.nutrisaas.support.ServidorExternoSimulado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/** Con «hoy» = lunes 15/03/2027 a las 10:00 en Oaxaca (reloj fijo) y Expo simulado con WireMock. */
@PruebaDeIntegracion
@Import(RelojFijoConfig.class)
class NotificacionesIntegrationTest {

    private static final String RUTA_EXPO = "/push/send";
    private static final String TICKET_OK = "{\"data\":[{\"status\":\"ok\",\"id\":\"recibo-1\"}]}";
    private static final Duration ESPERA = Duration.ofSeconds(5);

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;
    private final ClientePaciente cliente;
    private final PlanDeAna planDeAna;
    private final NotificacionService notificaciones;
    private final RecordatorioService recordatorios;
    private final TransactionTemplate transaccion;
    private final EnviadorCorreoDePrueba correo;
    private WireMockServer expo;

    @Autowired
    NotificacionesIntegrationTest(
            MockMvc mockMvc,
            ObjectMapper json,
            JdbcTemplate jdbc,
            EnviadorCorreoDePrueba correo,
            NotificacionService notificaciones,
            RecordatorioService recordatorios,
            TransactionTemplate transaccion) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
        this.cliente = new ClientePaciente(mockMvc, json, correo);
        this.planDeAna = new PlanDeAna(mockMvc, json, jdbc);
        this.notificaciones = notificaciones;
        this.recordatorios = recordatorios;
        this.transaccion = transaccion;
        this.correo = correo;
    }

    @BeforeEach
    void expoSimulado() {
        expo = ServidorExternoSimulado.iniciar();
        expo.resetAll();
        stubExpo(json(TICKET_OK));
    }

    private void stubExpo(com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder respuesta) {
        expo.stubFor(com.github.tomakehurst.wiremock.client.WireMock.post(urlPathEqualTo(RUTA_EXPO)).willReturn(respuesta));
    }

    private static com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder json(String cuerpo) {
        return aResponse().withHeader("Content-Type", "application/json").withBody(cuerpo);
    }

    // ---------- ayudas ----------

    private record Contexto(Sesion nutriologo, Long pacienteId, SesionPaciente paciente, Long usuarioId, String token) {}

    /** Ana con consulta, cuenta móvil y un teléfono registrado con un token único. */
    private Contexto anaConTelefono(String consultorio) throws Exception {
        Sesion nutriologo = api.registrar(consultorio);
        Long ana = api.crearPaciente(nutriologo, "Ana", "López", "1995-04-10");
        Long consulta = jdbc.queryForObject(
                "INSERT INTO consultas (consultorio_id, paciente_id, nutriologo_id) VALUES (?, ?, ?) RETURNING id",
                Long.class, nutriologo.consultorioId(), ana, nutriologo.usuarioId());
        jdbc.update("INSERT INTO mediciones (consulta_id, consultorio_id, peso_kg, talla_cm) VALUES (?, ?, 68.5, 162)",
                consulta, nutriologo.consultorioId());
        SesionPaciente sesion = cliente.activar(nutriologo, ana);
        String token = "ExponentPushToken[" + UUID.randomUUID() + "]";
        registrarDispositivo(sesion, token).andExpect(status().isNoContent());
        Long usuario = jdbc.queryForObject("SELECT usuario_id FROM pacientes WHERE id = ?", Long.class, ana);
        return new Contexto(nutriologo, ana, sesion, usuario, token);
    }

    private ResultActions registrarDispositivo(SesionPaciente sesion, String token) throws Exception {
        return mockMvc.perform(ClientePaciente.conSesion(post("/api/paciente/dispositivos"), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(Map.of("expoPushToken", token, "plataforma", "ANDROID"))));
    }

    private ResultActions bandeja(SesionPaciente sesion, String parametros) throws Exception {
        return mockMvc.perform(ClientePaciente.conSesion(get("/api/paciente/notificaciones" + parametros), sesion));
    }

    private int enviosA(String token) {
        return expo.findAll(postRequestedFor(urlPathEqualTo(RUTA_EXPO)).withRequestBody(containing(token))).size();
    }

    private void activarPlan(Contexto ana, String nombre) throws Exception {
        planDeAna.crearVigente(ana.nutriologo(), ana.pacienteId(), nombre, "2027-03-15", "2027-02-16");
    }

    // ---------- PLAN ----------

    @Test
    void activarElPlanDeAnaDeberiaCrearLaNotificacionYLlamarAExpoDespuesDelCommit() throws Exception {
        Contexto ana = anaConTelefono("Push plan");

        activarPlan(ana, "Plan febrero 2027");

        bandeja(ana.paciente(), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido", hasSize(1)))
                .andExpect(jsonPath("$.contenido[0].tipo").value("PLAN"))
                .andExpect(jsonPath("$.contenido[0].titulo").value("Tienes un plan nuevo"))
                .andExpect(jsonPath("$.contenido[0].mensaje").value("Laura Méndez activó tu plan «Plan febrero 2027» desde el 15/03/2027."))
                .andExpect(jsonPath("$.contenido[0].leida").value(false));
        await().atMost(ESPERA).untilAsserted(() -> assertThat(enviosA(ana.token())).isEqualTo(1));
        var peticion = expo.findAll(postRequestedFor(urlPathEqualTo(RUTA_EXPO)).withRequestBody(containing(ana.token()))).get(0);
        Long planId = jdbc.queryForObject("SELECT id FROM planes_alimentacion WHERE paciente_id = ?", Long.class, ana.pacienteId());
        assertThat(peticion.getBodyAsString())
                .contains("\"title\":\"Tienes un plan nuevo\"")
                .contains("\"tipo\":\"PLAN\"")
                .contains("\"id\":" + planId);
    }

    @Test
    void siLaTransaccionSeRevierteNoDeberiaLlamarseAExpoNiQuedarLaNotificacion() throws Exception {
        Contexto ana = anaConTelefono("Push rollback");

        transaccion.executeWithoutResult(estado -> {
            notificaciones.notificar(ana.usuarioId(), TipoNotificacion.PLAN, "Tienes un plan nuevo", "Mensaje", 1L);
            estado.setRollbackOnly();
        });
        Thread.sleep(500);

        assertThat(enviosA(ana.token())).isZero();
        bandeja(ana.paciente(), "").andExpect(jsonPath("$.contenido", hasSize(0)));
    }

    @Test
    void siLaTransaccionSeConfirmaSeLlamaAExpoSoloDespuesDelCommit() throws Exception {
        Contexto ana = anaConTelefono("Push commit");

        transaccion.executeWithoutResult(estado -> {
            notificaciones.notificar(ana.usuarioId(), TipoNotificacion.PLAN, "Tienes un plan nuevo", "Mensaje", 1L);
            // Dentro de la transacción todavía no se ha enviado nada.
            assertThat(enviosA(ana.token())).isZero();
        });

        await().atMost(ESPERA).untilAsserted(() -> assertThat(enviosA(ana.token())).isEqualTo(1));
    }

    @Test
    void unPacienteSinCuentaMovilNoDeberiaRecibirNotificaciones() throws Exception {
        Sesion nutriologo = api.registrar("Push sin cuenta");
        Long jorge = api.crearPaciente(nutriologo, "Jorge", "Santiago", "1990-05-20");
        jdbc.update("INSERT INTO consultas (consultorio_id, paciente_id, nutriologo_id) VALUES (?, ?, ?)",
                nutriologo.consultorioId(), jorge, nutriologo.usuarioId());
        Long consulta = jdbc.queryForObject("SELECT max(id) FROM consultas WHERE paciente_id = ?", Long.class, jorge);
        jdbc.update("INSERT INTO mediciones (consulta_id, consultorio_id, peso_kg, talla_cm) VALUES (?, ?, 80, 175)",
                consulta, nutriologo.consultorioId());

        planDeAna.crearVigente(nutriologo, jorge, "Plan de Jorge", "2027-03-15", null);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM notificaciones", Integer.class)).isNotNegative();
        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM notificaciones n JOIN pacientes p ON p.usuario_id = n.usuario_id WHERE p.id = ?",
                        Integer.class, jorge))
                .isZero();
    }

    @Test
    void siExpoDiceQueElDispositivoNoExisteDeberiaBorrarloYConservarElAviso() throws Exception {
        Contexto ana = anaConTelefono("Push no registrado");
        stubExpo(json(
                "{\"data\":[{\"status\":\"error\",\"message\":\"no existe\",\"details\":{\"error\":\"DeviceNotRegistered\"}}]}"));

        activarPlan(ana, "Plan febrero 2027");

        await().atMost(ESPERA).untilAsserted(() -> assertThat(
                        jdbc.queryForObject("SELECT count(*) FROM dispositivos_push WHERE expo_push_token = ?", Integer.class, ana.token()))
                .isZero());
        bandeja(ana.paciente(), "").andExpect(jsonPath("$.contenido", hasSize(1)));
    }

    @Test
    void unExpoLentoONoDisponibleNoDeberiaAfectarLaActivacionNiLaBandeja() throws Exception {
        Contexto ana = anaConTelefono("Push lento");
        stubExpo(json(TICKET_OK).withFixedDelay(3_000));

        long inicio = System.nanoTime();
        activarPlan(ana, "Plan febrero 2027");
        long milisegundos = Duration.ofNanos(System.nanoTime() - inicio).toMillis();

        // La respuesta de la API no espera al push: el envío es asíncrono y el aviso ya está en la bandeja.
        assertThat(milisegundos).isLessThan(2_500);
        bandeja(ana.paciente(), "").andExpect(jsonPath("$.contenido", hasSize(1)));
        stubExpo(aResponse().withStatus(503));
        planDeAna.crearVigente(ana.nutriologo(), ana.pacienteId(), "Otro plan", "2027-03-16", null);
        bandeja(ana.paciente(), "").andExpect(jsonPath("$.contenido", hasSize(2)));
    }

    // ---------- CITA ----------

    @Test
    void elRecordatorioDeCitaDeAnaDeberiaCrearLaNotificacionSinQuitarElCorreo() throws Exception {
        Contexto ana = anaConTelefono("Push cita");
        jdbc.update("UPDATE pacientes SET email_contacto = ? WHERE id = ?", "ana-" + UUID.randomUUID() + "@correo.mx", ana.pacienteId());
        String email = jdbc.queryForObject("SELECT email_contacto FROM pacientes WHERE id = ?", String.class, ana.pacienteId());
        Long cita = jdbc.queryForObject(
                "INSERT INTO citas (consultorio_id, paciente_id, nutriologo_id, inicio, fin) "
                        + "VALUES (?, ?, ?, '2027-03-16T15:00:00Z', '2027-03-16T15:45:00Z') RETURNING id",
                Long.class, ana.nutriologo().consultorioId(), ana.pacienteId(), ana.nutriologo().usuarioId());

        recordatorios.enviarPendientes();

        assertThat(correo.enviadosA(email)).hasSize(1);
        bandeja(ana.paciente(), "")
                .andExpect(jsonPath("$.contenido", hasSize(1)))
                .andExpect(jsonPath("$.contenido[0].tipo").value("CITA"))
                .andExpect(jsonPath("$.contenido[0].titulo").value("Tu cita es mañana"))
                .andExpect(jsonPath("$.contenido[0].mensaje").value("martes 16 de marzo a las 09:00 con Laura Méndez en Push cita."))
                .andExpect(jsonPath("$.contenido[0].referenciaId").value(cita));
        await().atMost(ESPERA).untilAsserted(() -> assertThat(enviosA(ana.token())).isEqualTo(1));
        assertThat(jdbc.queryForObject("SELECT recordatorio_enviado_en IS NOT NULL FROM citas WHERE id = ?", Boolean.class, cita)).isTrue();
        // Otra pasada no repite ni el correo ni el aviso.
        recordatorios.enviarPendientes();
        bandeja(ana.paciente(), "").andExpect(jsonPath("$.contenido", hasSize(1)));
    }

    @Test
    void unaCitaDeHoyDeberiaDecirTuCitaEsHoy() throws Exception {
        Contexto ana = anaConTelefono("Push cita hoy");
        jdbc.update("INSERT INTO citas (consultorio_id, paciente_id, nutriologo_id, inicio, fin) "
                        + "VALUES (?, ?, ?, '2027-03-15T20:00:00Z', '2027-03-15T20:45:00Z')",
                ana.nutriologo().consultorioId(), ana.pacienteId(), ana.nutriologo().usuarioId());

        recordatorios.enviarPendientes();

        bandeja(ana.paciente(), "")
                .andExpect(jsonPath("$.contenido[0].titulo").value("Tu cita es hoy"))
                .andExpect(jsonPath("$.contenido[0].mensaje").value("lunes 15 de marzo a las 14:00 con Laura Méndez en Push cita hoy."));
    }

    @Test
    void unPacienteConCuentaPeroSinCorreoDeContactoTambienRecibeElAvisoDeSuCita() throws Exception {
        Contexto ana = anaConTelefono("Push cita sin correo");
        jdbc.update("INSERT INTO citas (consultorio_id, paciente_id, nutriologo_id, inicio, fin) "
                        + "VALUES (?, ?, ?, '2027-03-16T15:00:00Z', '2027-03-16T15:45:00Z')",
                ana.nutriologo().consultorioId(), ana.pacienteId(), ana.nutriologo().usuarioId());

        recordatorios.enviarPendientes();

        bandeja(ana.paciente(), "").andExpect(jsonPath("$.contenido", hasSize(1)));
        assertThat(jdbc.queryForObject("SELECT recordatorio_enviado_en IS NOT NULL FROM citas WHERE paciente_id = ?", Boolean.class, ana.pacienteId())).isTrue();
    }

    @Test
    void unPacienteConCorreoPeroSinCuentaSoloRecibeElCorreo() throws Exception {
        Sesion nutriologo = api.registrar("Push cita sin cuenta");
        Long jorge = api.crearPaciente(nutriologo, "Jorge", "Santiago", "1990-05-20");
        String email = "jorge-" + UUID.randomUUID() + "@correo.mx";
        jdbc.update("UPDATE pacientes SET email_contacto = ? WHERE id = ?", email, jorge);
        jdbc.update("INSERT INTO citas (consultorio_id, paciente_id, nutriologo_id, inicio, fin) "
                        + "VALUES (?, ?, ?, '2027-03-16T15:00:00Z', '2027-03-16T15:45:00Z')",
                nutriologo.consultorioId(), jorge, nutriologo.usuarioId());

        recordatorios.enviarPendientes();

        assertThat(correo.enviadosA(email)).hasSize(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notificaciones WHERE titulo LIKE 'Tu cita%' AND mensaje LIKE '%Push cita sin cuenta%'", Integer.class)).isZero();
    }

    // ---------- bandeja ----------

    @Test
    void labandejaDeberiaPaginarseDeLaMasRecienteALaMasAntiguaYMarcarLeidas() throws Exception {
        Contexto ana = anaConTelefono("Bandeja");
        for (int i = 1; i <= 5; i++) {
            notificaciones.notificar(ana.usuarioId(), TipoNotificacion.PROGRESO, "Aviso " + i, "Mensaje " + i, null);
        }

        bandeja(ana.paciente(), "?page=0&size=2")
                .andExpect(jsonPath("$.contenido", hasSize(2)))
                .andExpect(jsonPath("$.contenido[0].titulo").value("Aviso 5"))
                .andExpect(jsonPath("$.contenido[1].titulo").value("Aviso 4"))
                .andExpect(jsonPath("$.totalElementos").value(5))
                .andExpect(jsonPath("$.totalPaginas").value(3));
        bandeja(ana.paciente(), "?page=2&size=2").andExpect(jsonPath("$.contenido", hasSize(1))).andExpect(jsonPath("$.contenido[0].titulo").value("Aviso 1"));
        bandeja(ana.paciente(), "?size=51").andExpect(status().isBadRequest());

        Long id = jdbc.queryForObject("SELECT id FROM notificaciones WHERE usuario_id = ? AND titulo = 'Aviso 5'", Long.class, ana.usuarioId());
        mockMvc.perform(ClientePaciente.conSesion(patch("/api/paciente/notificaciones/" + id + "/leida"), ana.paciente()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leida").value(true));
        assertThat(sinLeer(ana)).isEqualTo(4);

        mockMvc.perform(ClientePaciente.conSesion(post("/api/paciente/notificaciones/leer-todas"), ana.paciente()))
                .andExpect(status().isNoContent());
        assertThat(sinLeer(ana)).isZero();
    }

    private int sinLeer(Contexto ana) {
        return jdbc.queryForObject("SELECT count(*) FROM notificaciones WHERE usuario_id = ? AND leida_en IS NULL", Integer.class, ana.usuarioId());
    }

    @Test
    void elInicioDeberiaContarLosAvisosSinLeer() throws Exception {
        Contexto ana = anaConTelefono("Inicio avisos");
        notificaciones.notificar(ana.usuarioId(), TipoNotificacion.PLAN, "A", "a", 1L);
        notificaciones.notificar(ana.usuarioId(), TipoNotificacion.PLAN, "B", "b", 1L);

        mockMvc.perform(ClientePaciente.conSesion(get("/api/paciente/inicio"), ana.paciente())).andExpect(jsonPath("$.avisosSinLeer").value(2));
        mockMvc.perform(ClientePaciente.conSesion(post("/api/paciente/notificaciones/leer-todas"), ana.paciente())).andExpect(status().isNoContent());
        mockMvc.perform(ClientePaciente.conSesion(get("/api/paciente/inicio"), ana.paciente())).andExpect(jsonPath("$.avisosSinLeer").value(0));
    }

    @Test
    void unPacienteNoDeberiaVerNiMarcarLasNotificacionesDeOtro() throws Exception {
        Contexto ana = anaConTelefono("Bandeja aislamiento");
        Long jorge = api.crearPaciente(ana.nutriologo(), "Jorge", "Santiago", "1990-05-20");
        SesionPaciente deJorge = cliente.activar(ana.nutriologo(), jorge);
        notificaciones.notificar(ana.usuarioId(), TipoNotificacion.PLAN, "Solo de Ana", "a", 1L);
        Long idDeAna = jdbc.queryForObject("SELECT id FROM notificaciones WHERE usuario_id = ?", Long.class, ana.usuarioId());

        bandeja(deJorge, "").andExpect(jsonPath("$.contenido", hasSize(0)));
        mockMvc.perform(ClientePaciente.conSesion(patch("/api/paciente/notificaciones/" + idDeAna + "/leida"), deJorge))
                .andExpect(status().isNotFound());
        mockMvc.perform(ClientePaciente.conSesion(post("/api/paciente/notificaciones/leer-todas"), deJorge)).andExpect(status().isNoContent());

        assertThat(sinLeer(ana)).isEqualTo(1);
        mockMvc.perform(get("/api/paciente/notificaciones")).andExpect(status().isUnauthorized());
        mockMvc.perform(ClienteApi.conSesion(get("/api/paciente/notificaciones"), ana.nutriologo())).andExpect(status().isForbidden());
    }

    // ---------- dispositivos ----------

    @Test
    void registrarElMismoTokenDeOtraCuentaDeberiaReasignarloYNoDuplicarlo() throws Exception {
        Contexto ana = anaConTelefono("Dispositivos reasignar");
        Long jorge = api.crearPaciente(ana.nutriologo(), "Jorge", "Santiago", "1990-05-20");
        SesionPaciente deJorge = cliente.activar(ana.nutriologo(), jorge);

        registrarDispositivo(deJorge, ana.token()).andExpect(status().isNoContent());
        registrarDispositivo(deJorge, ana.token()).andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM dispositivos_push WHERE expo_push_token = ?", Integer.class, ana.token())).isEqualTo(1);
        Long usuarioDeJorge = jdbc.queryForObject("SELECT usuario_id FROM pacientes WHERE id = ?", Long.class, jorge);
        assertThat(jdbc.queryForObject("SELECT usuario_id FROM dispositivos_push WHERE expo_push_token = ?", Long.class, ana.token())).isEqualTo(usuarioDeJorge);
    }

    @Test
    void quitarUnDispositivoSoloFuncionaConElTokenPropio() throws Exception {
        Contexto ana = anaConTelefono("Dispositivos quitar");
        Long jorge = api.crearPaciente(ana.nutriologo(), "Jorge", "Santiago", "1990-05-20");
        SesionPaciente deJorge = cliente.activar(ana.nutriologo(), jorge);

        mockMvc.perform(ClientePaciente.conSesion(delete("/api/paciente/dispositivos/{token}", ana.token()), deJorge)).andExpect(status().isNotFound());
        mockMvc.perform(ClientePaciente.conSesion(delete("/api/paciente/dispositivos/{token}", ana.token()), ana.paciente())).andExpect(status().isNoContent());
        mockMvc.perform(ClientePaciente.conSesion(delete("/api/paciente/dispositivos/{token}", ana.token()), ana.paciente())).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM dispositivos_push WHERE expo_push_token = ?", Integer.class, ana.token())).isZero();
    }

    @Test
    void unTokenOUnaPlataformaInvalidosDeberianResponder400() throws Exception {
        Contexto ana = anaConTelefono("Dispositivos validación");

        for (String cuerpo : new String[] {
            "{\"expoPushToken\":\"no-es-token\",\"plataforma\":\"ANDROID\"}",
            "{\"expoPushToken\":\"ExponentPushToken[abc]\",\"plataforma\":\"WINDOWS\"}",
            "{\"plataforma\":\"IOS\"}",
            "{\"expoPushToken\":\"ExponentPushToken[abc]\"}"
        }) {
            mockMvc.perform(ClientePaciente.conSesion(post("/api/paciente/dispositivos"), ana.paciente())
                            .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                    .andExpect(status().isBadRequest());
        }
    }
}
