package mx.nutrisaas.notificaciones;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import mx.nutrisaas.progreso.service.RecordatorioProgresoService;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.ClientePaciente;
import mx.nutrisaas.support.ClientePaciente.SesionPaciente;
import mx.nutrisaas.support.EnviadorCorreoDePrueba;
import mx.nutrisaas.support.PlanDeAna;
import mx.nutrisaas.support.PruebaDeIntegracion;
import mx.nutrisaas.support.RelojLunesANuevesConfig;
import mx.nutrisaas.support.ServidorExternoSimulado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Con «ahora» = lunes 15/03/2027 a las 9:00 en Oaxaca (15:00 UTC): la hora del recordatorio semanal. */
@PruebaDeIntegracion
@Import(RelojLunesANuevesConfig.class)
class ProgresoSemanalIntegrationTest {

    private static final Duration ESPERA = Duration.ofSeconds(5);

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;
    private final ClientePaciente cliente;
    private final PlanDeAna planDeAna;
    private final RecordatorioProgresoService recordatorio;
    private WireMockServer expo;

    @Autowired
    ProgresoSemanalIntegrationTest(
            MockMvc mockMvc,
            ObjectMapper json,
            JdbcTemplate jdbc,
            EnviadorCorreoDePrueba correo,
            RecordatorioProgresoService recordatorio) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
        this.cliente = new ClientePaciente(mockMvc, json, correo);
        this.planDeAna = new PlanDeAna(mockMvc, json, jdbc);
        this.recordatorio = recordatorio;
    }

    @BeforeEach
    void expoSimulado() {
        expo = ServidorExternoSimulado.iniciar();
        expo.resetAll();
        expo.stubFor(com.github.tomakehurst.wiremock.client.WireMock.post(urlPathEqualTo("/push/send"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"data\":[{\"status\":\"ok\",\"id\":\"recibo\"}]}")));
    }

    private record Ana(Sesion nutriologo, Long pacienteId, Long usuarioId, SesionPaciente sesion, String token) {}

    /** Ana con cuenta móvil, teléfono y un plan vigente desde el 16/02/2027. */
    private Ana anaConPlan(String consultorio) throws Exception {
        Sesion nutriologo = api.registrar(consultorio);
        Long ana = api.crearPaciente(nutriologo, "Ana", "López", "1995-04-10");
        Long consulta = jdbc.queryForObject(
                "INSERT INTO consultas (consultorio_id, paciente_id, nutriologo_id) VALUES (?, ?, ?) RETURNING id",
                Long.class, nutriologo.consultorioId(), ana, nutriologo.usuarioId());
        jdbc.update("INSERT INTO mediciones (consulta_id, consultorio_id, peso_kg, talla_cm) VALUES (?, ?, 68.5, 162)",
                consulta, nutriologo.consultorioId());
        planDeAna.crearVigente(nutriologo, ana, "Plan febrero 2027", "2027-03-15", "2027-02-16");
        SesionPaciente sesion = cliente.activar(nutriologo, ana);
        String token = "ExponentPushToken[" + UUID.randomUUID() + "]";
        mockMvc.perform(ClientePaciente.conSesion(post("/api/paciente/dispositivos"), sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of("expoPushToken", token, "plataforma", "ANDROID"))))
                .andExpect(status().isNoContent());
        Long usuario = jdbc.queryForObject("SELECT usuario_id FROM pacientes WHERE id = ?", Long.class, ana);
        return new Ana(nutriologo, ana, usuario, sesion, token);
    }

    private void registro(Ana ana, String fecha) {
        jdbc.update("INSERT INTO registros_progreso (consultorio_id, paciente_id, fecha, peso_kg) VALUES (?, ?, ?::date, 68)",
                ana.nutriologo().consultorioId(), ana.pacienteId(), fecha);
    }

    private int avisos(Ana ana) {
        return jdbc.queryForObject("SELECT count(*) FROM notificaciones WHERE usuario_id = ? AND tipo = 'PROGRESO'", Integer.class, ana.usuarioId());
    }

    private int enviosA(String token) {
        return expo.findAll(postRequestedFor(urlPathEqualTo("/push/send")).withRequestBody(containing(token))).size();
    }

    // ---------- el ejemplo del contexto ----------

    @Test
    void siElUltimoRegistroEsDelOchoDeMarzoYHoyEsLunesALasNueveSeEnvia() throws Exception {
        Ana ana = anaConPlan("Semanal envía");
        registro(ana, "2027-03-08");

        int creados = recordatorio.enviarPendientes();

        assertThat(creados).isGreaterThanOrEqualTo(1);
        assertThat(avisos(ana)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                        "SELECT titulo || '|' || mensaje FROM notificaciones WHERE usuario_id = ? AND tipo = 'PROGRESO'", String.class, ana.usuarioId()))
                .isEqualTo("¿Ya te pesaste esta semana?|Registra tu peso para que tu nutrióloga vea tu avance.");
        await().atMost(ESPERA).untilAsserted(() -> assertThat(enviosA(ana.token())).isEqualTo(1));
        var peticion = expo.findAll(postRequestedFor(urlPathEqualTo("/push/send")).withRequestBody(containing(ana.token()))).get(0);
        assertThat(peticion.getBodyAsString()).contains("\"tipo\":\"PROGRESO\"");
    }

    @Test
    void siYaRegistroElQuinceDeMarzoNoSeEnvia() throws Exception {
        Ana ana = anaConPlan("Semanal ya registró");
        registro(ana, "2027-03-08");
        registro(ana, "2027-03-15");

        recordatorio.enviarPendientes();

        assertThat(avisos(ana)).isZero();
        assertThat(enviosA(ana.token())).isZero();
    }

    @Test
    void unRegistroDeHaceSeisDiasTodaviaCuentaComoReciente() throws Exception {
        Ana ana = anaConPlan("Semanal seis días");
        registro(ana, "2027-03-09");

        recordatorio.enviarPendientes();

        assertThat(avisos(ana)).isZero();
    }

    @Test
    void sinNingunRegistroPeroConPlanVigenteSeEnvia() throws Exception {
        Ana ana = anaConPlan("Semanal sin registros");

        recordatorio.enviarPendientes();

        assertThat(avisos(ana)).isEqualTo(1);
    }

    // ---------- quién queda fuera ----------

    @Test
    void sinPlanVigenteUnPlanFuturoOUnoFinalizadoNoSeEnvia() throws Exception {
        Ana ana = anaConPlan("Semanal planes");

        jdbc.update("UPDATE planes_alimentacion SET vigente_desde = '2027-03-16' WHERE paciente_id = ?", ana.pacienteId());
        recordatorio.enviarPendientes();
        assertThat(avisos(ana)).isZero();

        jdbc.update("UPDATE planes_alimentacion SET vigente_desde = '2027-02-01', vigente_hasta = '2027-03-14' WHERE paciente_id = ?", ana.pacienteId());
        recordatorio.enviarPendientes();
        assertThat(avisos(ana)).isZero();
    }

    @Test
    void unPacienteDadoDeBajaNoRecibeElRecordatorio() throws Exception {
        Ana ana = anaConPlan("Semanal baja");
        jdbc.update("UPDATE pacientes SET fecha_baja = now() WHERE id = ?", ana.pacienteId());

        recordatorio.enviarPendientes();

        assertThat(avisos(ana)).isZero();
    }

    @Test
    void unPacienteSinCuentaMovilNoRecibeElRecordatorio() throws Exception {
        Sesion nutriologo = api.registrar("Semanal sin cuenta");
        Long jorge = api.crearPaciente(nutriologo, "Jorge", "Santiago", "1990-05-20");
        jdbc.update("INSERT INTO consultas (consultorio_id, paciente_id, nutriologo_id) VALUES (?, ?, ?)",
                nutriologo.consultorioId(), jorge, nutriologo.usuarioId());
        Long consulta = jdbc.queryForObject("SELECT max(id) FROM consultas WHERE paciente_id = ?", Long.class, jorge);
        jdbc.update("INSERT INTO mediciones (consulta_id, consultorio_id, peso_kg, talla_cm) VALUES (?, ?, 80, 175)", consulta, nutriologo.consultorioId());
        planDeAna.crearVigente(nutriologo, jorge, "Plan de Jorge", "2027-03-15", null);

        recordatorio.enviarPendientes();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM pacientes WHERE id = ? AND usuario_id IS NULL", Integer.class, jorge)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notificaciones WHERE titulo = '¿Ya te pesaste esta semana?' AND created_at >= '2027-03-15'", Integer.class))
                .isNotNull();
    }

    @Test
    void lahoraSeEvaluaEnLaZonaDeCadaConsultorio() throws Exception {
        Ana enOaxaca = anaConPlan("Semanal Oaxaca");
        Ana enTokio = anaConPlan("Semanal Tokio");
        // 15:00 UTC del lunes son las 9:00 en Oaxaca, pero la 0:00 del martes en Tokio.
        jdbc.update("UPDATE consultorios SET zona_horaria = 'Asia/Tokyo' WHERE id = ?", enTokio.nutriologo().consultorioId());

        recordatorio.enviarPendientes();

        assertThat(avisos(enOaxaca)).isEqualTo(1);
        assertThat(avisos(enTokio)).isZero();
    }

    // ---------- una sola vez ----------

    @Test
    void repetirLaTareaLaMismaSemanaNoDeberiaAvisarDosVeces() throws Exception {
        Ana ana = anaConPlan("Semanal repetida");

        recordatorio.enviarPendientes();
        recordatorio.enviarPendientes();

        assertThat(avisos(ana)).isEqualTo(1);
    }

    @Test
    void dosEjecucionesSimultaneasNoDeberianAvisarDosVeces() throws Exception {
        Ana ana = anaConPlan("Semanal simultánea");
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        CountDownLatch salida = new CountDownLatch(1);
        List<Future<Integer>> ejecuciones = List.of(
                hilos.submit(() -> {
                    salida.await();
                    return recordatorio.enviarPendientes();
                }),
                hilos.submit(() -> {
                    salida.await();
                    return recordatorio.enviarPendientes();
                }));
        salida.countDown();

        for (Future<Integer> ejecucion : ejecuciones) {
            ejecucion.get();
        }
        hilos.shutdown();

        assertThat(avisos(ana)).isEqualTo(1);
        await().atMost(ESPERA).untilAsserted(() -> assertThat(enviosA(ana.token())).isEqualTo(1));
    }
}
