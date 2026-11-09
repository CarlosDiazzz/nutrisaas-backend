package mx.nutrisaas.suscripciones;

import static mx.nutrisaas.support.EscenarioSuscripcion.pagado;
import static mx.nutrisaas.support.EscenarioSuscripcion.prueba;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import mx.nutrisaas.shared.correo.MensajeCorreo;
import mx.nutrisaas.suscripciones.service.AvisoVencimientoService;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.ClientePaciente;
import mx.nutrisaas.support.ClientePaciente.SesionPaciente;
import mx.nutrisaas.support.EnviadorCorreoDePrueba;
import mx.nutrisaas.support.EscenarioSuscripcion;
import mx.nutrisaas.support.PruebaDeIntegracion;
import mx.nutrisaas.support.RelojAjustable;
import mx.nutrisaas.support.RelojAjustableConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Suscripción del consultorio (HU-30) con «hoy» = domingo 08/11/2026 a las 10:00 en Oaxaca y los consultorios de la
 * tabla de valores de prueba del Sprint 4.
 */
@PruebaDeIntegracion
@Import(RelojAjustableConfig.class)
class SuscripcionIntegrationTest {

    private static final String PROBLEMA_VENCIDA = "https://nutrisaas.mx/problemas/suscripcion-vencida";
    private static final String MENSAJE_VENCIDA =
            "Tu suscripción está vencida. Renueva tu plan para seguir registrando pacientes, consultas y planes.";
    private static final String MENSAJE_SUSPENDIDO = "Este consultorio está suspendido. Escribe a soporte@nutrisaas.mx.";

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;
    private final ClientePaciente clientePaciente;
    private final EnviadorCorreoDePrueba correo;
    private final EscenarioSuscripcion escenario;
    private final RelojAjustable reloj;
    private final AvisoVencimientoService avisos;

    @Autowired
    SuscripcionIntegrationTest(
            MockMvc mockMvc,
            ObjectMapper json,
            JdbcTemplate jdbc,
            EnviadorCorreoDePrueba correo,
            RelojAjustable reloj,
            AvisoVencimientoService avisos) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
        this.clientePaciente = new ClientePaciente(mockMvc, json, correo);
        this.correo = correo;
        this.escenario = new EscenarioSuscripcion(api, jdbc);
        this.reloj = reloj;
        this.avisos = avisos;
    }

    @BeforeEach
    void ponerElRelojEnElDiaDeLosValoresDePrueba() {
        reloj.fijar(RelojAjustableConfig.HOY_A_LAS_DIEZ);
        correo.restablecer();
    }

    // ---------- utilidades ----------

    private ResultActions pedir(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder peticion, Sesion sesion, Object cuerpo)
            throws Exception {
        return mockMvc.perform(ClienteApi.conSesion(peticion, sesion).contentType(MediaType.APPLICATION_JSON).content(api.aJson(cuerpo)));
    }

    private ResultActions altaDePaciente(Sesion sesion, String nombre) throws Exception {
        return pedir(post("/api/pacientes"), sesion, Map.of(
                "nombre", nombre, "primerApellido", "Prueba", "fechaNacimiento", "1990-05-20", "sexo", "F", "consentimiento", true));
    }

    private static String nombreUnico(String base) {
        return base + " " + UUID.randomUUID().toString().substring(0, 8);
    }

    // ---------- resultado esperado 9: la prueba de 30 días ----------

    @Test
    void unConsultorioRegistradoElOchoDeNoviembreDeberiaTenerPruebaProfesionalDeTreintaDias() throws Exception {
        Sesion sesion = api.registrar("Consultorio nuevo");

        mockMvc.perform(ClienteApi.conSesion(get("/api/suscripcion"), sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacion").value("PRUEBA"))
                .andExpect(jsonPath("$.soloLectura").value(false))
                .andExpect(jsonPath("$.vence").value("2026-12-07"))
                .andExpect(jsonPath("$.diasRestantes").value(30))
                .andExpect(jsonPath("$.plan.nombre").value("Profesional"))
                .andExpect(jsonPath("$.plan.precioMensual").value(499.00))
                .andExpect(jsonPath("$.plan.maxPacientes").value(150))
                .andExpect(jsonPath("$.plan.maxNutriologos").value(3))
                .andExpect(jsonPath("$.periodo.inicio").value("2026-11-08"))
                .andExpect(jsonPath("$.periodo.vence").value("2026-12-07"))
                .andExpect(jsonPath("$.periodo.esPrueba").value(true))
                .andExpect(jsonPath("$.pacientes.activos").value(0))
                .andExpect(jsonPath("$.pacientes.maximo").value(150))
                .andExpect(jsonPath("$.nutriologos.activos").value(1))
                .andExpect(jsonPath("$.nutriologos.maximo").value(3))
                .andExpect(jsonPath("$.siguientePago.desde").value("2026-12-08"))
                .andExpect(jsonPath("$.siguientePago.monto").value(499.00))
                .andExpect(jsonPath("$.instruccionesPago").isNotEmpty());

        // El periodo se guardó como [08/11, 08/12): fecha_fin es el primer día sin servicio.
        assertThat(jdbc.queryForObject(
                        "SELECT fecha_fin::text FROM suscripciones WHERE consultorio_id = ? AND es_prueba AND precio_mensual = 0",
                        String.class, sesion.consultorioId()))
                .isEqualTo("2026-12-08");
    }

    @Test
    void laFechaDeHoyDeberiaSalirDeLaZonaHorariaDelConsultorioYNoDeLaDelServidor() throws Exception {
        Sesion sesion = api.registrar("Consultorio en Tokio");
        jdbc.update("UPDATE consultorios SET zona_horaria = 'Asia/Tokyo' WHERE id = ?", sesion.consultorioId());
        reloj.fijar(Instant.parse("2026-11-08T16:00:00Z")); // en Tokio ya es el 9 a la 01:00

        // La prueba se creó el 08/11 (zona de México al registrarse): en Tokio «hoy» ya es 09/11 y faltan 29 días.
        mockMvc.perform(ClienteApi.conSesion(get("/api/suscripcion"), sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diasRestantes").value(29));
    }

    @Test
    void losPlanesActivosDeberianMostrarseConElActualMarcado() throws Exception {
        Sesion sesion = api.registrar("Consultorio que ve los planes");

        mockMvc.perform(ClienteApi.conSesion(get("/api/suscripcion/planes"), sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].nombre").value("Básico"))
                .andExpect(jsonPath("$[0].precioMensual").value(299.00))
                .andExpect(jsonPath("$[0].maxPacientes").value(30))
                .andExpect(jsonPath("$[0].actual").value(false))
                .andExpect(jsonPath("$[1].nombre").value("Profesional"))
                .andExpect(jsonPath("$[1].actual").value(true))
                .andExpect(jsonPath("$[2].nombre").value("Clínica"))
                .andExpect(jsonPath("$[2].maxPacientes").doesNotExist());
    }

    // ---------- solicitud de cambio de plan ----------

    @Test
    void solicitarUnCambioDePlanDeberiaAvisarAlAdministradorYQuedarEnLaBitacora() throws Exception {
        String nombre = nombreUnico("Solicitante");
        Sesion sesion = api.registrar(nombre);
        Short clinica = jdbc.queryForObject("SELECT id FROM planes_suscripcion WHERE nombre = 'Clínica'", Short.class);

        pedir(post("/api/suscripcion/solicitudes"), sesion, Map.of("planId", clinica, "comentario", "Queremos agregar a una segunda nutrióloga."))
                .andExpect(status().isAccepted());

        List<MensajeCorreo> correos = correo.enviadosA("pagos@nutrisaas.mx").stream()
                .filter(m -> m.asunto().contains(nombre))
                .toList();
        assertThat(correos).hasSize(1);
        assertThat(correos.get(0).asunto()).isEqualTo("Solicitud de cambio de plan: " + nombre);
        assertThat(correos.get(0).cuerpoHtml())
                .contains(nombre, "Profesional", "Clínica", "Queremos agregar a una segunda nutrióloga.", sesion.correo());
        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM bitacora_accesos WHERE accion = 'SOLICITUD_CAMBIO_PLAN' AND consultorio_id = ? AND recurso_id = ?",
                        Integer.class, sesion.consultorioId(), clinica.longValue()))
                .isEqualTo(1);
    }

    @Test
    void unaSolicitudConUnPlanInexistenteOSinPlanDeberiaRechazarse() throws Exception {
        Sesion sesion = api.registrar("Solicitud inválida");

        pedir(post("/api/suscripcion/solicitudes"), sesion, Map.of("planId", 9999)).andExpect(status().isNotFound());
        pedir(post("/api/suscripcion/solicitudes"), sesion, Map.of("comentario", "sin plan")).andExpect(status().isBadRequest());
    }

    @Test
    void solicitarElCambioYVerLaSuscripcionDeberianSeguirFuncionandoConLaSuscripcionVencida() throws Exception {
        Sesion sesion = escenario.consultorio(nombreUnico("Vencida que solicita"), pagado("Profesional", "10-01", "11-01"));
        Short clinica = jdbc.queryForObject("SELECT id FROM planes_suscripcion WHERE nombre = 'Clínica'", Short.class);

        mockMvc.perform(ClienteApi.conSesion(get("/api/suscripcion"), sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacion").value("VENCIDA"))
                .andExpect(jsonPath("$.soloLectura").value(true))
                .andExpect(jsonPath("$.vence").value("2026-10-31"))
                .andExpect(jsonPath("$.periodo").doesNotExist())
                .andExpect(jsonPath("$.siguientePago.desde").value("2026-11-01"));
        pedir(post("/api/suscripcion/solicitudes"), sesion, Map.of("planId", clinica)).andExpect(status().isAccepted());
        mockMvc.perform(ClienteApi.conSesion(get("/api/suscripcion/planes"), sesion)).andExpect(status().isOk());
    }

    // ---------- resultado esperado 4: solo lectura de NutriFit ----------

    @Test
    void nutriFitVencidaDeberiaConsultarPeroNoEscribirYSuPacienteSeguirUsandoLaApp() throws Exception {
        Sesion nutriFit = api.registrar(nombreUnico("NutriFit Huatulco"));
        Long ana = api.crearPaciente(nutriFit, "Ana", "López");
        SesionPaciente paciente = clientePaciente.activar(nutriFit, ana);
        escenario.reemplazarPeriodos(nutriFit.consultorioId(), pagado("Profesional", "10-01", "11-01"));

        // Lectura: sigue igual que antes (también el PDF del plan, que es un GET).
        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes"), nutriFit)).andExpect(status().isOk());
        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes/" + ana), nutriFit)).andExpect(status().isOk());
        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes/" + ana + "/expediente"), nutriFit)).andExpect(status().isOk());

        // Escritura: 403 con el problema exacto del contexto.
        altaDePaciente(nutriFit, "Luis")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value(PROBLEMA_VENCIDA))
                .andExpect(jsonPath("$.title").value("Suscripción vencida"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.codigo").value("SUSCRIPCION_VENCIDA"))
                .andExpect(jsonPath("$.detail").value(MENSAJE_VENCIDA));
        pedir(put("/api/pacientes/" + ana + "/expediente"), nutriFit, Map.of("notas", "x"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SUSCRIPCION_VENCIDA"));
        // El filtro actúa antes de buscar el plan: cualquier id recibe el mismo 403 con la suscripción vencida.
        pedir(post("/api/planes/1/activar"), nutriFit, Map.of("desde", "2026-11-08"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SUSCRIPCION_VENCIDA"));
        mockMvc.perform(ClienteApi.conSesion(delete("/api/pacientes/" + ana), nutriFit))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SUSCRIPCION_VENCIDA"));

        // El paciente no se ve afectado: registra su peso, ve su inicio y su bandeja.
        mockMvc.perform(ClientePaciente.conSesion(
                                put("/api/paciente/registros/2026-11-08").contentType(MediaType.APPLICATION_JSON).content("{\"pesoKg\": 67.3}"),
                                paciente))
                .andExpect(status().isOk());
        mockMvc.perform(ClientePaciente.conSesion(get("/api/paciente/inicio"), paciente)).andExpect(status().isOk());
        mockMvc.perform(ClientePaciente.conSesion(get("/api/paciente/notificaciones"), paciente)).andExpect(status().isOk());

        // Al renovar (un periodo nuevo que empieza hoy), la escritura se habilita de inmediato.
        escenario.reemplazarPeriodos(
                nutriFit.consultorioId(), pagado("Profesional", "10-01", "11-01"), pagado("Profesional", "11-08", "12-08"));
        altaDePaciente(nutriFit, "Luis").andExpect(status().isCreated());
    }

    // ---------- resultado esperado 5: límite de pacientes ----------

    @Test
    void elPacienteTreintaYUnoDeVidaSanaDeberiaResponder409YLaBajaDeUnoLiberaElCupo() throws Exception {
        Sesion vidaSana = escenario.consultorio(nombreUnico("Consultorio Vida Sana"), pagado("Básico", "10-15", "11-15"));
        escenario.agregarPacientesActivos(vidaSana.consultorioId(), 30);

        altaDePaciente(vidaSana, "Paciente31")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("https://nutrisaas.mx/problemas/limite-pacientes"))
                .andExpect(jsonPath("$.codigo").value("LIMITE_PACIENTES"))
                .andExpect(jsonPath("$.detail").value(
                        "Llegaste al límite de 30 pacientes activos de tu plan Básico. Cambia de plan o da de baja pacientes que ya no atiendes."));
        mockMvc.perform(ClienteApi.conSesion(get("/api/suscripcion"), vidaSana))
                .andExpect(jsonPath("$.pacientes.activos").value(30))
                .andExpect(jsonPath("$.pacientes.maximo").value(30));

        Long unoDeLosRellenos = jdbc.queryForObject(
                "SELECT min(id) FROM pacientes WHERE consultorio_id = ? AND fecha_baja IS NULL", Long.class, vidaSana.consultorioId());
        mockMvc.perform(ClienteApi.conSesion(delete("/api/pacientes/" + unoDeLosRellenos), vidaSana)).andExpect(status().isNoContent());
        altaDePaciente(vidaSana, "Paciente31").andExpect(status().isCreated());
        altaDePaciente(vidaSana, "Paciente32").andExpect(status().isConflict());
    }

    @Test
    void dosAltasSimultaneasConVeintinueveActivosDeberianDarExactamenteUn201YUn409() throws Exception {
        Sesion vidaSana = escenario.consultorio(nombreUnico("Vida Sana concurrente"), pagado("Básico", "10-15", "11-15"));
        escenario.agregarPacientesActivos(vidaSana.consultorioId(), 29);

        List<Integer> estados = altasEnParalelo(vidaSana, 2);

        assertThat(estados).containsExactlyInAnyOrder(201, 409);
        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM pacientes WHERE consultorio_id = ? AND fecha_baja IS NULL", Integer.class, vidaSana.consultorioId()))
                .isEqualTo(30);
    }

    @Test
    void variasAltasSimultaneasNuncaDeberianPasarseDelLimite() throws Exception {
        Sesion vidaSana = escenario.consultorio(nombreUnico("Vida Sana muy concurrente"), pagado("Básico", "10-15", "11-15"));
        escenario.agregarPacientesActivos(vidaSana.consultorioId(), 27);

        List<Integer> estados = altasEnParalelo(vidaSana, 6);

        assertThat(estados.stream().filter(e -> e == 201)).hasSize(3);
        assertThat(estados.stream().filter(e -> e == 409)).hasSize(3);
        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM pacientes WHERE consultorio_id = ? AND fecha_baja IS NULL", Integer.class, vidaSana.consultorioId()))
                .isEqualTo(30);
    }

    /** Lanza las altas a la vez (con una barrera) y devuelve el código HTTP de cada una. */
    private List<Integer> altasEnParalelo(Sesion sesion, int cantidad) throws Exception {
        ExecutorService hilos = Executors.newFixedThreadPool(cantidad);
        CountDownLatch salida = new CountDownLatch(cantidad);
        try {
            List<Future<Integer>> resultados = new ArrayList<>();
            for (int i = 0; i < cantidad; i++) {
                String nombre = "Simultaneo" + i;
                resultados.add(hilos.submit(() -> {
                    salida.countDown();
                    salida.await();
                    return altaDePaciente(sesion, nombre).andReturn().getResponse().getStatus();
                }));
            }
            List<Integer> estados = new ArrayList<>();
            for (Future<Integer> resultado : resultados) {
                estados.add(resultado.get());
            }
            return estados;
        } finally {
            hilos.shutdownNow();
        }
    }

    @Test
    void elPlanClinicaNoTieneLimiteDePacientes() throws Exception {
        Sesion clinica = escenario.consultorio(nombreUnico("Clínica Alimenta"), pagado("Clínica", "11-06", "12-06"));
        escenario.agregarPacientesActivos(clinica.consultorioId(), 400);

        altaDePaciente(clinica, "Paciente401").andExpect(status().isCreated());
        mockMvc.perform(ClienteApi.conSesion(get("/api/suscripcion"), clinica))
                .andExpect(jsonPath("$.pacientes.activos").value(401))
                .andExpect(jsonPath("$.pacientes.maximo").doesNotExist());
    }

    // ---------- resultado esperado 7: consultorio suspendido ----------

    @Test
    void unConsultorioSuspendidoNoDeberiaEntrarNiRenovarPeroSuPacienteSiYAlReactivarVuelveAEntrar() throws Exception {
        Sesion etla = api.registrar(nombreUnico("Bienestar Etla"));
        Long paciente = api.crearPaciente(etla, "Ana", "López");
        SesionPaciente sesionPaciente = clientePaciente.activar(etla, paciente);
        escenario.reemplazarPeriodos(etla.consultorioId(), pagado("Básico", "11-01", "12-01"));
        escenario.cambiarEstado(etla.consultorioId(), "SUSPENDIDO");

        // Login web: 403 con el mensaje de suspensión (y la contraseña correcta).
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of("email", etla.correo(), "password", ClienteApi.CONTRASENA))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("CONSULTORIO_SUSPENDIDO"))
                .andExpect(jsonPath("$.detail").value(MENSAJE_SUSPENDIDO));
        // Contraseña incorrecta: sigue sin revelar el estado del consultorio.
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of("email", etla.correo(), "password", "otra-contrasena-equivocada"))))
                .andExpect(status().isUnauthorized());
        // Refresh: rechazado.
        mockMvc.perform(post("/api/auth/refresh").cookie(etla.cookieRenovacion()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value(MENSAJE_SUSPENDIDO));
        // Un token de acceso aún vigente también se rechaza, en lectura y en escritura.
        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes"), etla))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("CONSULTORIO_SUSPENDIDO"))
                .andExpect(jsonPath("$.detail").value(MENSAJE_SUSPENDIDO));
        altaDePaciente(etla, "Luis").andExpect(status().isForbidden()).andExpect(jsonPath("$.codigo").value("CONSULTORIO_SUSPENDIDO"));
        // Cerrar sesión sí se permite.
        mockMvc.perform(post("/api/auth/logout").cookie(etla.cookieRenovacion())).andExpect(status().is2xxSuccessful());

        // El paciente no se ve afectado.
        mockMvc.perform(post("/api/auth/movil/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of("email", sesionPaciente.correo(), "password", ClientePaciente.CONTRASENA))))
                .andExpect(status().isOk());
        mockMvc.perform(ClientePaciente.conSesion(get("/api/paciente/inicio"), sesionPaciente)).andExpect(status().isOk());

        // Al reactivar, la nutrióloga vuelve a entrar.
        escenario.cambiarEstado(etla.consultorioId(), "ACTIVO");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of("email", etla.correo(), "password", ClienteApi.CONTRASENA))))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM bitacora_accesos WHERE accion = 'LOGIN' AND resultado = 'DENEGADO' AND consultorio_id = ?",
                        Integer.class, etla.consultorioId()))
                .isEqualTo(1);
    }

    // ---------- resultado esperado 8: avisos por correo ----------

    @Test
    void vidaSanaDeberiaRecibirElAvisoDeSieteDiasElSieteYElDeUnDiaElTrece() throws Exception {
        Sesion vidaSana = escenario.consultorio(nombreUnico("Consultorio Vida Sana"), pagado("Básico", "10-15", "11-15"));

        // 07/11 a las 8:00 en Oaxaca (14:00 UTC): faltan 7 días para el 14/11.
        reloj.fijar(Instant.parse("2026-11-07T14:00:00Z"));
        avisos.enviarPendientes();
        List<MensajeCorreo> primero = correo.enviadosA(vidaSana.correo());
        assertThat(primero).hasSize(1);
        assertThat(primero.get(0).asunto()).isEqualTo("Tu suscripción de NutriSaaS vence en 7 días");
        assertThat(primero.get(0).cuerpoHtml())
                .contains("Hola", "Laura", "Básico", "sábado 14 de noviembre de 2026", "/nutriologo/consultorio?tab=suscripcion", "cuenta CLABE de NutriSaaS")
                .doesNotContain("periodo de prueba");

        // Correr la tarea otra vez el mismo día no duplica el correo.
        avisos.enviarPendientes();
        avisos.enviarPendientes();
        assertThat(correo.enviadosA(vidaSana.correo())).hasSize(1);

        // 13/11: falta un día.
        reloj.fijar(Instant.parse("2026-11-13T14:00:00Z"));
        avisos.enviarPendientes();
        avisos.enviarPendientes();
        assertThat(correo.enviadosA(vidaSana.correo())).extracting(MensajeCorreo::asunto)
                .containsExactly("Tu suscripción de NutriSaaS vence en 7 días", "Tu suscripción de NutriSaaS vence mañana");

        // 14/11: el último día con servicio.
        reloj.fijar(Instant.parse("2026-11-14T14:00:00Z"));
        avisos.enviarPendientes();
        assertThat(correo.enviadosA(vidaSana.correo())).extracting(MensajeCorreo::asunto).last()
                .isEqualTo("Tu suscripción de NutriSaaS venció hoy");

        // 15/11: ya venció, no hay más avisos.
        reloj.fijar(Instant.parse("2026-11-15T14:00:00Z"));
        avisos.enviarPendientes();
        assertThat(correo.enviadosA(vidaSana.correo())).hasSize(3);
    }

    @Test
    void elAvisoSoloSaleALasOchoDeLaZonaHorariaDelConsultorio() throws Exception {
        Sesion vidaSana = escenario.consultorio(nombreUnico("Vida Sana a deshoras"), pagado("Básico", "10-15", "11-15"));

        reloj.fijar(Instant.parse("2026-11-07T13:00:00Z")); // 07:00 en Oaxaca
        avisos.enviarPendientes();
        reloj.fijar(Instant.parse("2026-11-07T15:00:00Z")); // 09:00 en Oaxaca
        avisos.enviarPendientes();
        assertThat(correo.enviadosA(vidaSana.correo())).isEmpty();

        reloj.fijar(Instant.parse("2026-11-07T14:00:00Z")); // 08:00
        avisos.enviarPendientes();
        assertThat(correo.enviadosA(vidaSana.correo())).hasSize(1);
    }

    @Test
    void lasPruebasPorVencerYLosPeriodosPagadosRecibenAvisoPeroLosSuspendidosYVencidosNo() throws Exception {
        Sesion mitla = escenario.consultorio(nombreUnico("Nutrición Integral Mitla"), prueba("10-13", "11-13"));
        Sesion nutriFit = escenario.consultorio(nombreUnico("NutriFit vencida"), pagado("Profesional", "10-01", "11-01"));
        Sesion etla = escenario.consultorio(nombreUnico("Etla suspendida"), pagado("Básico", "10-15", "11-15"));
        escenario.cambiarEstado(etla.consultorioId(), "SUSPENDIDO");
        Sesion nutriSalud = escenario.consultorio(nombreUnico("NutriSalud"), pagado("Profesional", "11-01", "12-01"));

        reloj.fijar(Instant.parse("2026-11-05T14:00:00Z")); // a Mitla le faltan 7 días (vence el 12/11)
        avisos.enviarPendientes();

        List<MensajeCorreo> deMitla = correo.enviadosA(mitla.correo());
        assertThat(deMitla).hasSize(1);
        assertThat(deMitla.get(0).cuerpoHtml()).contains("periodo de prueba", "jueves 12 de noviembre de 2026");
        assertThat(correo.enviadosA(nutriSalud.correo())).as("a NutriSalud le faltan 25 días").isEmpty();
        assertThat(correo.enviadosA(etla.correo())).isEmpty();
        // NutriFit ya estaba vencida el 05/11 (venció el 31/10).
        assertThat(correo.enviadosA(nutriFit.correo())).isEmpty();
    }

    @Test
    void unAvisoQueNoSePudoEnviarDeberiaReintentarseSinQuedarRegistradoComoEnviado() throws Exception {
        Sesion vidaSana = escenario.consultorio(nombreUnico("Vida Sana con falla"), pagado("Básico", "10-15", "11-15"));
        reloj.fijar(Instant.parse("2026-11-07T14:00:00Z"));

        correo.simularFalla(true);
        avisos.enviarPendientes();
        assertThat(correo.enviadosA(vidaSana.correo())).isEmpty();

        correo.simularFalla(false);
        avisos.enviarPendientes();
        assertThat(correo.enviadosA(vidaSana.correo())).hasSize(1);
    }

    @Test
    void lasPeticionesDeSuscripcionDeUnPacienteODeUnaSesionAnonimaDeberianRechazarse() throws Exception {
        mockMvc.perform(get("/api/suscripcion")).andExpect(status().isUnauthorized());
        Sesion sesion = api.registrar("Para el paciente");
        Long paciente = api.crearPaciente(sesion, "Ana", "López");
        SesionPaciente sesionPaciente = clientePaciente.activar(sesion, paciente);

        mockMvc.perform(ClientePaciente.conSesion(get("/api/suscripcion"), sesionPaciente)).andExpect(status().isForbidden());
        mockMvc.perform(ClientePaciente.conSesion(get("/api/suscripcion/planes"), sesionPaciente)).andExpect(status().isForbidden());
        mockMvc.perform(ClientePaciente.conSesion(post("/api/suscripcion/solicitudes")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"planId\": 1}"),
                        sesionPaciente))
                .andExpect(status().isForbidden());
    }

    @Test
    void laRespuestaDeSolicitudInvalidaNoDeberiaRevelarElSql() throws Exception {
        Sesion sesion = api.registrar("Comentario largo");
        String comentario = "x".repeat(501);

        pedir(post("/api/suscripcion/solicitudes"), sesion, Map.of("planId", 1, "comentario", comentario))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("no son válidos")));
    }
}
