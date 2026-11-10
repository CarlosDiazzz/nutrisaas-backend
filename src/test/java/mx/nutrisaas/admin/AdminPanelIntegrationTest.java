package mx.nutrisaas.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInRelativeOrder;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import mx.nutrisaas.admin.service.AdministradorService;
import mx.nutrisaas.support.ClienteAdmin;
import mx.nutrisaas.support.ClienteAdmin.SesionAdmin;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.ClientePaciente;
import mx.nutrisaas.support.ClientePaciente.SesionPaciente;
import mx.nutrisaas.support.EnviadorCorreoDePrueba;
import mx.nutrisaas.support.EscenarioAdmin;
import mx.nutrisaas.support.EscenarioAdmin.Consultorios;
import mx.nutrisaas.support.PruebaDeIntegracion;
import mx.nutrisaas.support.RelojAjustable;
import mx.nutrisaas.support.RelojAjustableConfig;
import mx.nutrisaas.support.RelojPanelAdminConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Panel del administrador (HU-29) con «hoy» = domingo 08/11/2026 a las 10:00 en Oaxaca y los seis consultorios de la tabla
 * de valores de prueba del Sprint 4. Tiene su propio contexto (y su propio PostgreSQL): las métricas suman todos los
 * consultorios de la base.
 */
@PruebaDeIntegracion
@Import(RelojPanelAdminConfig.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AdminPanelIntegrationTest {

    private static final String PROBLEMA_LIMITE = "LIMITE_PACIENTES";

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final ClienteApi api;
    private final ClientePaciente clientePaciente;
    private final EnviadorCorreoDePrueba correo;
    private final EscenarioAdmin escenarioAdmin;
    private final RelojAjustable reloj;
    private final ClienteAdmin clienteAdmin;

    private Consultorios c;
    private SesionAdmin admin;
    private Short basico;
    private Short profesional;
    private Short clinica;

    @Autowired
    AdminPanelIntegrationTest(
            MockMvc mockMvc,
            ObjectMapper json,
            JdbcTemplate jdbc,
            EnviadorCorreoDePrueba correo,
            RelojAjustable reloj,
            AdministradorService administradores) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.json = json;
        this.api = new ClienteApi(mockMvc, json);
        this.clientePaciente = new ClientePaciente(mockMvc, json, correo);
        this.correo = correo;
        this.escenarioAdmin = new EscenarioAdmin(api, jdbc);
        this.reloj = reloj;
        this.clienteAdmin = new ClienteAdmin(mockMvc, json, administradores);
    }

    @BeforeAll
    void armarElEscenario() throws Exception {
        reloj.fijar(RelojAjustableConfig.HOY_A_LAS_DIEZ);
        c = escenarioAdmin.crear();
        admin = clienteAdmin.crearYEntrar();
        basico = idDelPlan("Básico");
        profesional = idDelPlan("Profesional");
        clinica = idDelPlan("Clínica");
    }

    @BeforeEach
    void relojDelDiaDeLosValoresDePrueba() {
        reloj.fijar(RelojAjustableConfig.HOY_A_LAS_DIEZ);
        correo.restablecer();
    }

    @AfterEach
    void dejarTodoComoAlPrincipio() {
        escenarioAdmin.restablecer();
    }

    // ---------- utilidades ----------

    private Short idDelPlan(String nombre) {
        return jdbc.queryForObject("SELECT id FROM planes_suscripcion WHERE nombre = ?", Short.class, nombre);
    }

    private ResultActions comoAdmin(MockHttpServletRequestBuilder peticion) throws Exception {
        return mockMvc.perform(ClienteAdmin.conSesion(peticion, admin));
    }

    private ResultActions comoAdmin(MockHttpServletRequestBuilder peticion, Object cuerpo) throws Exception {
        return mockMvc.perform(ClienteAdmin.conSesion(peticion, admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(cuerpo)));
    }

    private Map<String, Object> pago(Short planId, int meses, String monto, String referencia) {
        Map<String, Object> cuerpo = new HashMap<>();
        cuerpo.put("planId", planId);
        cuerpo.put("meses", meses);
        cuerpo.put("monto", new java.math.BigDecimal(monto));
        cuerpo.put("metodo", "TRANSFERENCIA");
        cuerpo.put("referencia", referencia);
        cuerpo.put("pagadoEl", "2026-11-08");
        return cuerpo;
    }

    private ResultActions altaDePaciente(Sesion sesion, String nombre) throws Exception {
        return mockMvc.perform(ClienteApi.conSesion(post("/api/pacientes"), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                        "nombre", nombre, "primerApellido", "Nuevo", "fechaNacimiento", "1990-05-20", "sexo", "F", "consentimiento", true))));
    }

    private ResultActions iniciarSesionWeb(Sesion sesion) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", sesion.correo(), "password", ClienteApi.CONTRASENA))));
    }

    // ---------- resultado esperado 1: el panel ----------

    @Test
    void elPanelDeberiaMostrarLasMetricasDeLaTablaDeValoresDePrueba() throws Exception {
        comoAdmin(get("/api/admin/resumen"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consultorios.activos").value(4))
                .andExpect(jsonPath("$.consultorios.deDePago").value(3))
                .andExpect(jsonPath("$.consultorios.enPrueba").value(1))
                .andExpect(jsonPath("$.ingresoMensualRecurrente").value(1697.00))
                .andExpect(jsonPath("$.porVencer.total").value(2))
                .andExpect(jsonPath("$.porVencer.enPrueba").value(1))
                .andExpect(jsonPath("$.suspendidosOVencidos").value(2))
                .andExpect(jsonPath("$.uso.nutriologos").value(13))
                .andExpect(jsonPath("$.uso.pacientesActivos").value(686))
                .andExpect(jsonPath("$.uso.pacientesConAppMovil").value(0))
                .andExpect(jsonPath("$.uso.planesVigentes").value(0))
                .andExpect(jsonPath("$.uso.citasEstaSemana").value(0));
    }

    @Test
    void elIngresoMensualNoDeberiaContarLaPruebaLaVencidaNiLaSuspendida() throws Exception {
        // 499 (NutriSalud) + 299 (Vida Sana) + 899 (Alimenta): sin Mitla (prueba), NutriFit (vencida) ni Etla (suspendida).
        comoAdmin(get("/api/admin/resumen")).andExpect(jsonPath("$.ingresoMensualRecurrente").value(499 + 299 + 899));
    }

    @Test
    void losQueRequierenAtencionDeberianIrOrdenadosPorLaFechaEnQueVencen() throws Exception {
        comoAdmin(get("/api/admin/resumen"))
                .andExpect(jsonPath("$.totalRequierenAtencion").value(4))
                .andExpect(jsonPath("$.requierenAtencion", hasSize(4)))
                .andExpect(jsonPath("$.requierenAtencion[*].nombre", containsInRelativeOrder(
                        "NutriFit Huatulco", "Nutrición Integral Mitla", "Consultorio Vida Sana", "Bienestar Etla")))
                .andExpect(jsonPath("$.requierenAtencion[0].situacion").value("VENCIDA"))
                .andExpect(jsonPath("$.requierenAtencion[0].vence").value("2026-10-31"))
                .andExpect(jsonPath("$.requierenAtencion[1].situacion").value("PRUEBA_POR_VENCER"))
                .andExpect(jsonPath("$.requierenAtencion[1].enPrueba").value(true))
                .andExpect(jsonPath("$.requierenAtencion[2].situacion").value("POR_VENCER"))
                .andExpect(jsonPath("$.requierenAtencion[3].situacion").value("SUSPENDIDO"))
                .andExpect(jsonPath("$.requierenAtencion[3].vence").doesNotExist());
    }

    @Test
    void laSerieDeLaGraficaDeberiaContarLosConsultoriosActivosAlCierreDeCadaMes() throws Exception {
        comoAdmin(get("/api/admin/resumen/consultorios-por-mes?meses=6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[*].mes", containsInRelativeOrder("2026-06", "2026-07", "2026-08", "2026-09", "2026-10", "2026-11")))
                // Junio a agosto: ninguno. Septiembre: solo NutriSalud. Octubre: NutriSalud, Mitla, Vida Sana y NutriFit.
                // Noviembre (al día de hoy): los 4 activos de la tarjeta.
                .andExpect(jsonPath("$[0].activos").value(0))
                .andExpect(jsonPath("$[1].activos").value(0))
                .andExpect(jsonPath("$[2].activos").value(0))
                .andExpect(jsonPath("$[3].activos").value(1))
                .andExpect(jsonPath("$[4].activos").value(4))
                .andExpect(jsonPath("$[5].activos").value(4));
    }

    @Test
    void laSerieDeberiaAceptarOtroNumeroDeMesesYRechazarValoresFueraDeRango() throws Exception {
        comoAdmin(get("/api/admin/resumen/consultorios-por-mes?meses=2")).andExpect(jsonPath("$", hasSize(2)));
        comoAdmin(get("/api/admin/resumen/consultorios-por-mes?meses=0")).andExpect(status().isBadRequest());
        comoAdmin(get("/api/admin/resumen/consultorios-por-mes?meses=25")).andExpect(status().isBadRequest());
    }

    // ---------- lista, filtros y detalle ----------

    @Test
    void laListaDeberiaMostrarLosSeisConsultoriosConSuSituacionYSusConteos() throws Exception {
        comoAdmin(get("/api/admin/consultorios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(6))
                .andExpect(jsonPath("$.contenido", hasSize(6)))
                .andExpect(jsonPath("$.contenido[?(@.nombre=='NutriSalud')].responsable").value("Laura Méndez"))
                .andExpect(jsonPath("$.contenido[?(@.nombre=='NutriSalud')].plan").value("Profesional"))
                .andExpect(jsonPath("$.contenido[?(@.nombre=='NutriSalud')].situacion").value("AL_CORRIENTE"))
                .andExpect(jsonPath("$.contenido[?(@.nombre=='NutriSalud')].nutriologos").value(3))
                .andExpect(jsonPath("$.contenido[?(@.nombre=='NutriSalud')].pacientesActivos").value(142))
                .andExpect(jsonPath("$.contenido[?(@.nombre=='NutriSalud')].vence").value("2026-11-30"))
                .andExpect(jsonPath("$.contenido[?(@.nombre=='Nutrición Integral Mitla')].situacion").value("PRUEBA_POR_VENCER"))
                .andExpect(jsonPath("$.contenido[?(@.nombre=='Nutrición Integral Mitla')].enPrueba").value(true))
                .andExpect(jsonPath("$.contenido[?(@.nombre=='Nutrición Integral Mitla')].vence").value("2026-11-12"))
                .andExpect(jsonPath("$.contenido[?(@.nombre=='Consultorio Vida Sana')].situacion").value("POR_VENCER"))
                .andExpect(jsonPath("$.contenido[?(@.nombre=='Clínica Alimenta')].pacientesActivos").value(388))
                .andExpect(jsonPath("$.contenido[?(@.nombre=='NutriFit Huatulco')].situacion").value("VENCIDA"))
                .andExpect(jsonPath("$.contenido[?(@.nombre=='NutriFit Huatulco')].vence").value("2026-10-31"))
                .andExpect(jsonPath("$.contenido[?(@.nombre=='Bienestar Etla')].situacion").value("SUSPENDIDO"))
                .andExpect(jsonPath("$.contenido[?(@.nombre=='Bienestar Etla')].vence").value(org.hamcrest.Matchers.contains(org.hamcrest.Matchers.nullValue())));
    }

    @Test
    void laListaDeberiaFiltrarPorSituacionYPorPlan() throws Exception {
        comoAdmin(get("/api/admin/consultorios?situacion=VENCIDA"))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].nombre").value("NutriFit Huatulco"));
        comoAdmin(get("/api/admin/consultorios?situacion=AL_CORRIENTE"))
                .andExpect(jsonPath("$.contenido[*].nombre", containsInAnyOrder("NutriSalud", "Clínica Alimenta")));
        comoAdmin(get("/api/admin/consultorios?planId=" + profesional))
                .andExpect(jsonPath("$.contenido[*].nombre", containsInAnyOrder("NutriSalud", "Nutrición Integral Mitla", "NutriFit Huatulco")));
        comoAdmin(get("/api/admin/consultorios?planId=" + clinica + "&situacion=AL_CORRIENTE"))
                .andExpect(jsonPath("$.contenido[*].nombre", containsInAnyOrder("Clínica Alimenta")));
        comoAdmin(get("/api/admin/consultorios?situacion=PRUEBA")).andExpect(jsonPath("$.totalElementos").value(0));
    }

    @Test
    void conAtencionLaListaDeberiaMostrarSoloLosQueRequierenAtencionEnElOrdenDelPanel() throws Exception {
        comoAdmin(get("/api/admin/consultorios?atencion=true"))
                .andExpect(jsonPath("$.totalElementos").value(4))
                .andExpect(jsonPath("$.contenido[*].nombre", containsInRelativeOrder(
                        "NutriFit Huatulco", "Nutrición Integral Mitla", "Consultorio Vida Sana", "Bienestar Etla")));
        // Se combina con los demás filtros.
        comoAdmin(get("/api/admin/consultorios?atencion=true&situacion=POR_VENCER"))
                .andExpect(jsonPath("$.contenido[*].nombre", containsInAnyOrder("Consultorio Vida Sana")));
        comoAdmin(get("/api/admin/consultorios?atencion=false")).andExpect(jsonPath("$.totalElementos").value(6));
    }

    @Test
    void laBusquedaDeberiaEncontrarPorConsultorioPorResponsableYPorCorreoSinImportarMayusculasNiAcentos() throws Exception {
        comoAdmin(get("/api/admin/consultorios?q=nutricion"))
                .andExpect(jsonPath("$.contenido[*].nombre", containsInAnyOrder("Nutrición Integral Mitla")));
        comoAdmin(get("/api/admin/consultorios?q=INTEGRAL"))
                .andExpect(jsonPath("$.contenido[*].nombre", containsInAnyOrder("Nutrición Integral Mitla")));
        comoAdmin(get("/api/admin/consultorios?q=nutrifit"))
                .andExpect(jsonPath("$.contenido[*].nombre", containsInAnyOrder("NutriFit Huatulco")));
        comoAdmin(get("/api/admin/consultorios?q=ivan morales"))
                .andExpect(jsonPath("$.contenido[*].nombre", containsInAnyOrder("NutriFit Huatulco")));
        comoAdmin(get("/api/admin/consultorios?q=Rocío"))
                .andExpect(jsonPath("$.contenido[*].nombre", containsInAnyOrder("Clínica Alimenta")));
        comoAdmin(get("/api/admin/consultorios?q=" + c.etla().correo().substring(0, 12)))
                .andExpect(jsonPath("$.contenido[*].nombre", containsInAnyOrder("Bienestar Etla")));
        comoAdmin(get("/api/admin/consultorios?q=no-existe-nadie-asi")).andExpect(jsonPath("$.totalElementos").value(0));
    }

    @Test
    void laListaDeberiaPaginarYValidarLosParametros() throws Exception {
        comoAdmin(get("/api/admin/consultorios?size=2&page=1"))
                .andExpect(jsonPath("$.contenido", hasSize(2)))
                .andExpect(jsonPath("$.pagina").value(1))
                .andExpect(jsonPath("$.tamano").value(2))
                .andExpect(jsonPath("$.totalElementos").value(6))
                .andExpect(jsonPath("$.totalPaginas").value(3));
        comoAdmin(get("/api/admin/consultorios?size=2&page=9"))
                .andExpect(jsonPath("$.contenido", hasSize(0)))
                .andExpect(jsonPath("$.totalElementos").value(6));
        comoAdmin(get("/api/admin/consultorios?size=0")).andExpect(status().isBadRequest());
        comoAdmin(get("/api/admin/consultorios?size=51")).andExpect(status().isBadRequest());
        comoAdmin(get("/api/admin/consultorios?page=-1")).andExpect(status().isBadRequest());
        comoAdmin(get("/api/admin/consultorios?situacion=NO_EXISTE")).andExpect(status().isBadRequest());
    }

    @Test
    void elDetalleDeNutriSaludDeberiaMostrarSuSuscripcionYSuConsultorio() throws Exception {
        comoAdmin(get("/api/admin/consultorios/" + c.nutriSalud().consultorioId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("NutriSalud"))
                .andExpect(jsonPath("$.estado").value("ACTIVO"))
                .andExpect(jsonPath("$.situacion").value("AL_CORRIENTE"))
                .andExpect(jsonPath("$.motivoSuspension").doesNotExist())
                .andExpect(jsonPath("$.suscripcion.plan.nombre").value("Profesional"))
                .andExpect(jsonPath("$.suscripcion.plan.maxPacientes").value(150))
                .andExpect(jsonPath("$.suscripcion.periodo.inicio").value("2026-11-01"))
                .andExpect(jsonPath("$.suscripcion.periodo.vence").value("2026-11-30"))
                .andExpect(jsonPath("$.suscripcion.vence").value("2026-11-30"))
                .andExpect(jsonPath("$.suscripcion.diasRestantes").value(23))
                .andExpect(jsonPath("$.suscripcion.pacientes.activos").value(142))
                .andExpect(jsonPath("$.suscripcion.pacientes.maximo").value(150))
                .andExpect(jsonPath("$.suscripcion.nutriologos.activos").value(3))
                .andExpect(jsonPath("$.suscripcion.nutriologos.maximo").value(3))
                .andExpect(jsonPath("$.suscripcion.nuevoPeriodoInicia").value("2026-12-01"))
                .andExpect(jsonPath("$.consultorio.responsable").value("Laura Méndez"))
                .andExpect(jsonPath("$.consultorio.correoResponsable").value(c.nutriSalud().correo()))
                .andExpect(jsonPath("$.consultorio.zonaHoraria").value("America/Mexico_City"))
                .andExpect(jsonPath("$.uso.pacientesActivos").value(142));
    }

    @Test
    void elNuevoPeriodoDeUnConsultorioVencidoDeberiaEmpezarHoy() throws Exception {
        comoAdmin(get("/api/admin/consultorios/" + c.nutriFit().consultorioId()))
                .andExpect(jsonPath("$.situacion").value("VENCIDA"))
                .andExpect(jsonPath("$.suscripcion.periodo").doesNotExist())
                .andExpect(jsonPath("$.suscripcion.vence").value("2026-10-31"))
                .andExpect(jsonPath("$.suscripcion.nuevoPeriodoInicia").value("2026-11-08"));
    }

    @Test
    void unConsultorioInexistenteDeberiaResponder404EnTodasLasRutasPorConsultorio() throws Exception {
        long inexistente = 2_000_000_000L;

        comoAdmin(get("/api/admin/consultorios/" + inexistente)).andExpect(status().isNotFound());
        comoAdmin(get("/api/admin/consultorios/" + inexistente + "/periodos")).andExpect(status().isNotFound());
        comoAdmin(post("/api/admin/consultorios/" + inexistente + "/pagos"), pago(profesional, 1, "499", "x")).andExpect(status().isNotFound());
        comoAdmin(post("/api/admin/consultorios/" + inexistente + "/cambio-plan"), Map.of("planId", clinica)).andExpect(status().isNotFound());
        comoAdmin(post("/api/admin/consultorios/" + inexistente + "/suspender"), Map.of("motivo", "x")).andExpect(status().isNotFound());
        comoAdmin(post("/api/admin/consultorios/" + inexistente + "/reactivar")).andExpect(status().isNotFound());
    }

    // ---------- resultado esperado 2: registrar un pago ----------

    @Test
    void registrarElPagoDeNutriSaludDeberiaCrearElPeriodoDelPrimeroDeDiciembre() throws Exception {
        comoAdmin(post("/api/admin/consultorios/" + c.nutriSalud().consultorioId() + "/pagos"), pago(profesional, 1, "499.00", "SPEI 8827331"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.inicio").value("2026-12-01"))
                .andExpect(jsonPath("$.vence").value("2026-12-31"))
                .andExpect(jsonPath("$.plan").value("Profesional"))
                .andExpect(jsonPath("$.precioMensual").value(499.00))
                .andExpect(jsonPath("$.esPrueba").value(false))
                .andExpect(jsonPath("$.pago.monto").value(499.00))
                .andExpect(jsonPath("$.pago.metodo").value("TRANSFERENCIA"))
                .andExpect(jsonPath("$.pago.referencia").value("SPEI 8827331"));

        // El periodo se guardó como [01/12, 01/01): fecha_fin es el primer día sin servicio.
        assertThat(jdbc.queryForObject(
                        "SELECT fecha_inicio::text || ' / ' || fecha_fin::text FROM suscripciones WHERE consultorio_id = ? "
                                + "ORDER BY fecha_inicio DESC LIMIT 1",
                        String.class, c.nutriSalud().consultorioId()))
                .isEqualTo("2026-12-01 / 2027-01-01");
        // Sigue al corriente y ahora vence el 31/12.
        comoAdmin(get("/api/admin/consultorios/" + c.nutriSalud().consultorioId()))
                .andExpect(jsonPath("$.situacion").value("AL_CORRIENTE"))
                .andExpect(jsonPath("$.suscripcion.vence").value("2026-12-31"))
                .andExpect(jsonPath("$.suscripcion.periodo.vence").value("2026-11-30"))
                .andExpect(jsonPath("$.suscripcion.nuevoPeriodoInicia").value("2027-01-01"));
        // Y el nutriólogo lo ve en su suscripción.
        mockMvc.perform(ClienteApi.conSesion(get("/api/suscripcion"), c.nutriSalud()))
                .andExpect(jsonPath("$.vence").value("2026-12-31"))
                .andExpect(jsonPath("$.situacion").value("AL_CORRIENTE"));
    }

    @Test
    void elHistorialDeberiaMostrarElPeriodoNuevoConSuPagoYLaPruebaSinPago() throws Exception {
        comoAdmin(post("/api/admin/consultorios/" + c.nutriSalud().consultorioId() + "/pagos"), pago(profesional, 1, "499.00", "SPEI 8827331"))
                .andExpect(status().isCreated());

        comoAdmin(get("/api/admin/consultorios/" + c.nutriSalud().consultorioId() + "/periodos"))
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].inicio").value("2026-12-01"))
                .andExpect(jsonPath("$[0].pago.referencia").value("SPEI 8827331"))
                .andExpect(jsonPath("$[1].inicio").value("2026-11-01"))
                .andExpect(jsonPath("$[1].pago").doesNotExist())
                .andExpect(jsonPath("$[3].esPrueba").value(true))
                .andExpect(jsonPath("$[3].precioMensual").value(0))
                .andExpect(jsonPath("$[3].pago").doesNotExist());
    }

    @Test
    void unPagoDeVariosMesesDeberiaDurarEseTiempoYElMontoPuedeLlevarDescuento() throws Exception {
        comoAdmin(post("/api/admin/consultorios/" + c.nutriSalud().consultorioId() + "/pagos"), pago(profesional, 3, "1347.30", "SPEI 1"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.inicio").value("2026-12-01"))
                .andExpect(jsonPath("$.vence").value("2027-02-28"))
                .andExpect(jsonPath("$.precioMensual").value(499.00))
                .andExpect(jsonPath("$.pago.monto").value(1347.30));
    }

    @Test
    void elPeriodoNuevoDeberiaTomarElPrecioDelCatalogoEnEseMomentoYLosAnterioresConservarElSuyo() throws Exception {
        comoAdmin(put("/api/admin/planes/" + profesional), planAdmin("Profesional", "549.00", 150, 3, true)).andExpect(status().isOk());

        comoAdmin(post("/api/admin/consultorios/" + c.nutriSalud().consultorioId() + "/pagos"), pago(profesional, 1, "549.00", "SPEI 2"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.precioMensual").value(549.00));

        assertThat(jdbc.queryForList(
                        "SELECT precio_mensual FROM suscripciones WHERE consultorio_id = ? AND NOT es_prueba ORDER BY fecha_inicio",
                        java.math.BigDecimal.class, c.nutriSalud().consultorioId()))
                .extracting(java.math.BigDecimal::intValue)
                .containsExactly(499, 499, 549);
    }

    @Test
    void lasValidacionesDelPagoDeberianResponder400() throws Exception {
        String ruta = "/api/admin/consultorios/" + c.nutriSalud().consultorioId() + "/pagos";
        Map<String, Object> cero = pago(profesional, 0, "499", "x");
        Map<String, Object> trece = pago(profesional, 13, "499", "x");
        Map<String, Object> sinMonto = pago(profesional, 1, "0", "x");
        Map<String, Object> montoNegativo = pago(profesional, 1, "-5", "x");
        Map<String, Object> metodo = pago(profesional, 1, "499", "x");
        metodo.put("metodo", "BITCOIN");
        Map<String, Object> futuro = pago(profesional, 1, "499", "x");
        futuro.put("pagadoEl", "2026-11-09");
        Map<String, Object> sinFecha = pago(profesional, 1, "499", "x");
        sinFecha.remove("pagadoEl");
        Map<String, Object> sinPlan = pago(profesional, 1, "499", "x");
        sinPlan.remove("planId");
        Map<String, Object> referenciaLarga = pago(profesional, 1, "499", "x".repeat(81));

        for (Map<String, Object> invalido : List.of(cero, trece, sinMonto, montoNegativo, metodo, futuro, sinFecha, sinPlan, referenciaLarga)) {
            comoAdmin(post(ruta), invalido).andExpect(status().isBadRequest());
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM pagos_suscripcion WHERE consultorio_id = ?", Integer.class, c.nutriSalud().consultorioId()))
                .as("ningún pago inválido se guardó")
                .isZero();
    }

    @Test
    void unPlanInexistenteOInactivoNoSePuedeCobrar() throws Exception {
        String ruta = "/api/admin/consultorios/" + c.nutriSalud().consultorioId() + "/pagos";
        comoAdmin(post(ruta), pago((short) 9999, 1, "499", "x")).andExpect(status().isNotFound());

        jdbc.update("UPDATE planes_suscripcion SET activo = false WHERE id = ?", clinica);
        comoAdmin(post(ruta), pago(clinica, 1, "899", "x")).andExpect(status().isNotFound());
    }

    @Test
    void dosPagosSimultaneosDelMismoConsultorioDeberianCrearPeriodosContiguosSinTraslape() throws Exception {
        Long consultorio = c.nutriSalud().consultorioId();
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        CountDownLatch salida = new CountDownLatch(2);
        try {
            List<Future<Integer>> resultados = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                String referencia = "SPEI simultáneo " + i;
                resultados.add(hilos.submit(() -> {
                    salida.countDown();
                    salida.await();
                    return comoAdmin(post("/api/admin/consultorios/" + consultorio + "/pagos"), pago(profesional, 1, "499", referencia))
                            .andReturn().getResponse().getStatus();
                }));
            }
            for (Future<Integer> resultado : resultados) {
                assertThat(resultado.get()).isEqualTo(201);
            }
        } finally {
            hilos.shutdownNow();
        }

        assertThat(jdbc.queryForList(
                        "SELECT fecha_inicio::text || ' / ' || fecha_fin::text FROM suscripciones WHERE consultorio_id = ? "
                                + "AND fecha_inicio >= '2026-12-01' ORDER BY fecha_inicio",
                        String.class, consultorio))
                .containsExactly("2026-12-01 / 2027-01-01", "2027-01-01 / 2027-02-01");
    }

    // ---------- resultado esperado 3: pagar un consultorio vencido ----------

    @Test
    void elPagoDeNutriFitDeberiaEmpezarHoyYHabilitarLaEscrituraDeInmediato() throws Exception {
        altaDePaciente(c.nutriFit(), "Luis")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("SUSCRIPCION_VENCIDA"));

        comoAdmin(post("/api/admin/consultorios/" + c.nutriFit().consultorioId() + "/pagos"), pago(profesional, 1, "499.00", "SPEI 3"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.inicio").value("2026-11-08"))
                .andExpect(jsonPath("$.vence").value("2026-12-07"));

        assertThat(jdbc.queryForObject(
                        "SELECT fecha_inicio::text || ' / ' || fecha_fin::text FROM suscripciones WHERE consultorio_id = ? "
                                + "ORDER BY fecha_inicio DESC LIMIT 1",
                        String.class, c.nutriFit().consultorioId()))
                .isEqualTo("2026-11-08 / 2026-12-08");
        altaDePaciente(c.nutriFit(), "Luis").andExpect(status().isCreated());
    }

    // ---------- resultado esperado 6: cambiar de plan ----------

    @Test
    void cambiarNutriSaludABasicoDeberiaResponder409PorqueTiene142PacientesYElLimiteEs30() throws Exception {
        comoAdmin(post("/api/admin/consultorios/" + c.nutriSalud().consultorioId() + "/cambio-plan"), Map.of("planId", basico))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value(PROBLEMA_LIMITE))
                .andExpect(jsonPath("$.detail").value(
                        "Llegaste al límite de 30 pacientes activos de tu plan Básico. Cambia de plan o da de baja pacientes que ya no atiendes."));

        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM suscripciones WHERE consultorio_id = ? AND cancelada_en IS NOT NULL",
                        Integer.class, c.nutriSalud().consultorioId()))
                .as("no se canceló nada")
                .isZero();
    }

    @Test
    void cambiarNutriSaludAClinicaDeberiaDejarElPeriodoDeHoyAlPrimeroDeDiciembreYCancelarElAnterior() throws Exception {
        comoAdmin(post("/api/admin/consultorios/" + c.nutriSalud().consultorioId() + "/cambio-plan"), Map.of("planId", clinica))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suscripcion.plan.nombre").value("Clínica"))
                .andExpect(jsonPath("$.suscripcion.periodo.inicio").value("2026-11-08"))
                .andExpect(jsonPath("$.suscripcion.periodo.vence").value("2026-11-30"))
                .andExpect(jsonPath("$.suscripcion.pacientes.maximo").doesNotExist());

        assertThat(jdbc.queryForObject(
                        "SELECT fecha_inicio::text || ' / ' || fecha_fin::text || ' / ' || precio_mensual::int FROM suscripciones "
                                + "WHERE consultorio_id = ? AND cancelada_en IS NULL AND fecha_inicio = '2026-11-08'",
                        String.class, c.nutriSalud().consultorioId()))
                .isEqualTo("2026-11-08 / 2026-12-01 / 899");
        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM suscripciones WHERE consultorio_id = ? AND fecha_inicio = '2026-11-01' AND cancelada_en IS NOT NULL",
                        Integer.class, c.nutriSalud().consultorioId()))
                .as("el periodo anterior quedó cancelado")
                .isEqualTo(1);

        // El historial lo muestra como «Cancelado (cambio de plan)» y el periodo nuevo sin pago.
        comoAdmin(get("/api/admin/consultorios/" + c.nutriSalud().consultorioId() + "/periodos"))
                .andExpect(jsonPath("$[0].inicio").value("2026-11-08"))
                .andExpect(jsonPath("$[0].plan").value("Clínica"))
                .andExpect(jsonPath("$[0].cancelado").value(false))
                .andExpect(jsonPath("$[0].pago").doesNotExist())
                .andExpect(jsonPath("$[1].inicio").value("2026-11-01"))
                .andExpect(jsonPath("$[1].cancelado").value(true));
        // El nutriólogo ve su plan nuevo sin límite de pacientes.
        mockMvc.perform(ClienteApi.conSesion(get("/api/suscripcion"), c.nutriSalud()))
                .andExpect(jsonPath("$.plan.nombre").value("Clínica"))
                .andExpect(jsonPath("$.pacientes.maximo").doesNotExist());
    }

    @Test
    void cambiarDePlanUnaPruebaDeberiaConservarQueEsPruebaYSuPrecioCero() throws Exception {
        comoAdmin(post("/api/admin/consultorios/" + c.mitla().consultorioId() + "/cambio-plan"), Map.of("planId", clinica))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suscripcion.periodo.esPrueba").value(true))
                .andExpect(jsonPath("$.situacion").value("PRUEBA_POR_VENCER"));

        assertThat(jdbc.queryForObject(
                        "SELECT precio_mensual::int FROM suscripciones WHERE consultorio_id = ? AND cancelada_en IS NULL AND es_prueba",
                        Integer.class, c.mitla().consultorioId()))
                .isZero();
    }

    @Test
    void elCambioDePlanTieneSusReglas() throws Exception {
        // El mismo plan: 409. Plan inexistente: 404. Sin periodo vigente (NutriFit): 409.
        comoAdmin(post("/api/admin/consultorios/" + c.nutriSalud().consultorioId() + "/cambio-plan"), Map.of("planId", profesional))
                .andExpect(status().isConflict());
        comoAdmin(post("/api/admin/consultorios/" + c.nutriSalud().consultorioId() + "/cambio-plan"), Map.of("planId", 9999))
                .andExpect(status().isNotFound());
        comoAdmin(post("/api/admin/consultorios/" + c.nutriFit().consultorioId() + "/cambio-plan"), Map.of("planId", clinica))
                .andExpect(status().isConflict());
        comoAdmin(post("/api/admin/consultorios/" + c.nutriSalud().consultorioId() + "/cambio-plan"), Map.of())
                .andExpect(status().isBadRequest());
    }

    @Test
    void sePuedeBajarDePlanSiLosPacientesCaben() throws Exception {
        // Mitla tiene 18 pacientes: caben en el plan Básico (30).
        comoAdmin(post("/api/admin/consultorios/" + c.mitla().consultorioId() + "/cambio-plan"), Map.of("planId", basico))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suscripcion.plan.nombre").value("Básico"))
                .andExpect(jsonPath("$.suscripcion.pacientes.maximo").value(30));
    }

    // ---------- resultado esperado 7: suspender y reactivar ----------

    @Test
    void suspenderUnConsultorioDeberiaExigirUnMotivo() throws Exception {
        String ruta = "/api/admin/consultorios/" + c.nutriSalud().consultorioId() + "/suspender";

        comoAdmin(post(ruta), Map.of()).andExpect(status().isBadRequest());
        comoAdmin(post(ruta), Map.of("motivo", "   ")).andExpect(status().isBadRequest());
        comoAdmin(post(ruta), Map.of("motivo", "x".repeat(256))).andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT estado FROM consultorios WHERE id = ?", String.class, c.nutriSalud().consultorioId()))
                .isEqualTo("ACTIVO");
    }

    @Test
    void suspenderDeberiaBloquearALaNutriologaPeroNoAlPacienteYReactivarDevolverleElAcceso() throws Exception {
        Sesion nutriSalud = c.nutriSalud();
        Long paciente = api.crearPaciente(nutriSalud, "Paciente", "Con App");
        SesionPaciente sesionPaciente = clientePaciente.activar(nutriSalud, paciente);

        comoAdmin(post("/api/admin/consultorios/" + nutriSalud.consultorioId() + "/suspender"), Map.of("motivo", "Falta de pago"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("SUSPENDIDO"))
                .andExpect(jsonPath("$.situacion").value("SUSPENDIDO"))
                .andExpect(jsonPath("$.motivoSuspension").value("Falta de pago"));

        iniciarSesionWeb(nutriSalud)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Este consultorio está suspendido. Escribe a soporte@nutrisaas.mx."));
        // Un token de acceso aún vigente también se rechaza.
        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes"), nutriSalud)).andExpect(status().isForbidden());
        // El paciente sigue usando la app; no se borró nada.
        mockMvc.perform(ClientePaciente.conSesion(get("/api/paciente/inicio"), sesionPaciente)).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM pacientes WHERE id = ? AND fecha_baja IS NULL", Integer.class, paciente)).isEqualTo(1);

        comoAdmin(post("/api/admin/consultorios/" + nutriSalud.consultorioId() + "/reactivar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ACTIVO"))
                .andExpect(jsonPath("$.motivoSuspension").doesNotExist());
        iniciarSesionWeb(nutriSalud).andExpect(status().isOk());
    }

    @Test
    void suspenderDeberiaRevocarLasSesionesAbiertasDeSuPersonalAunDespuesDeReactivar() throws Exception {
        Sesion nutriSalud = c.nutriSalud();
        Sesion otra = api.agregarNutriologoConSesion(jdbc, nutriSalud, "Segunda");
        Sesion deOtroConsultorio = c.alimenta();

        comoAdmin(post("/api/admin/consultorios/" + nutriSalud.consultorioId() + "/suspender"), Map.of("motivo", "Falta de pago"))
                .andExpect(status().isOk());
        comoAdmin(post("/api/admin/consultorios/" + nutriSalud.consultorioId() + "/reactivar")).andExpect(status().isOk());

        // Los tokens de renovación de toda su gente quedaron revocados: hay que iniciar sesión de nuevo.
        mockMvc.perform(post("/api/auth/refresh").cookie(nutriSalud.cookieRenovacion())).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/refresh").cookie(otra.cookieRenovacion())).andExpect(status().isUnauthorized());
        // Y las de otro consultorio siguen vivas.
        mockMvc.perform(post("/api/auth/refresh").cookie(deOtroConsultorio.cookieRenovacion())).andExpect(status().isOk());
        iniciarSesionWeb(nutriSalud).andExpect(status().isOk());
    }

    @Test
    void suspenderDosVecesOReactivarUnoActivoDeberiaResponder409() throws Exception {
        Long id = c.nutriSalud().consultorioId();

        comoAdmin(post("/api/admin/consultorios/" + id + "/reactivar")).andExpect(status().isConflict());
        comoAdmin(post("/api/admin/consultorios/" + id + "/suspender"), Map.of("motivo", "Falta de pago")).andExpect(status().isOk());
        comoAdmin(post("/api/admin/consultorios/" + id + "/suspender"), Map.of("motivo", "Otra vez")).andExpect(status().isConflict());
    }

    @Test
    void etlaDeberiaVerSuMotivoDeSuspensionYReactivarseDesdeElPanel() throws Exception {
        comoAdmin(post("/api/admin/consultorios/" + c.etla().consultorioId() + "/reactivar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacion").value("AL_CORRIENTE"))
                .andExpect(jsonPath("$.suscripcion.vence").value("2026-11-30"));
        iniciarSesionWeb(c.etla()).andExpect(status().isOk());
    }

    // ---------- catálogo de planes ----------

    private Map<String, Object> planAdmin(String nombre, String precio, Integer maxPacientes, Integer maxNutriologos, Boolean activo) {
        Map<String, Object> cuerpo = new HashMap<>();
        cuerpo.put("nombre", nombre);
        cuerpo.put("precioMensual", new java.math.BigDecimal(precio));
        cuerpo.put("maxPacientes", maxPacientes);
        cuerpo.put("maxNutriologos", maxNutriologos);
        cuerpo.put("activo", activo);
        return cuerpo;
    }

    @Test
    void elCatalogoDeberiaListarLosPlanesConCuantosConsultoriosLosTienen() throws Exception {
        comoAdmin(get("/api/admin/planes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[?(@.nombre=='Básico')].precioMensual").value(299.00))
                .andExpect(jsonPath("$[?(@.nombre=='Básico')].consultorios").value(2))
                .andExpect(jsonPath("$[?(@.nombre=='Profesional')].consultorios").value(2))
                .andExpect(jsonPath("$[?(@.nombre=='Clínica')].consultorios").value(1))
                .andExpect(jsonPath("$[?(@.nombre=='Clínica')].maxPacientes").value(org.hamcrest.Matchers.contains(org.hamcrest.Matchers.nullValue())))
                .andExpect(jsonPath("$[*].activo", containsInAnyOrder(true, true, true)));
    }

    @Test
    void sePuedeCrearUnPlanYQuedaActivo() throws Exception {
        comoAdmin(post("/api/admin/planes"), planAdmin("Equipo", "649.00", 300, 5, null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Equipo"))
                .andExpect(jsonPath("$.precioMensual").value(649.00))
                .andExpect(jsonPath("$.maxPacientes").value(300))
                .andExpect(jsonPath("$.maxNutriologos").value(5))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.consultorios").value(0));
        comoAdmin(get("/api/admin/planes")).andExpect(jsonPath("$", hasSize(4)));
        // El nutriólogo ya lo ve entre los planes disponibles.
        mockMvc.perform(ClienteApi.conSesion(get("/api/suscripcion/planes"), c.nutriSalud())).andExpect(jsonPath("$", hasSize(4)));
    }

    @Test
    void sePuedeCrearUnPlanSinLimites() throws Exception {
        comoAdmin(post("/api/admin/planes"), planAdmin("Sin tope", "1299.00", null, null, null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.maxPacientes").isEmpty())
                .andExpect(jsonPath("$.maxNutriologos").isEmpty());
    }

    @Test
    void lasValidacionesDelPlanDeberianResponder400O409() throws Exception {
        comoAdmin(post("/api/admin/planes"), planAdmin("", "100", 10, 1, null)).andExpect(status().isBadRequest());
        comoAdmin(post("/api/admin/planes"), planAdmin("Barato", "-1", 10, 1, null)).andExpect(status().isBadRequest());
        comoAdmin(post("/api/admin/planes"), planAdmin("Cero pacientes", "100", 0, 1, null)).andExpect(status().isBadRequest());
        comoAdmin(post("/api/admin/planes"), planAdmin("Cero nutriólogos", "100", 10, 0, null)).andExpect(status().isBadRequest());
        comoAdmin(post("/api/admin/planes"), planAdmin("x".repeat(61), "100", 10, 1, null)).andExpect(status().isBadRequest());
        comoAdmin(post("/api/admin/planes"), planAdmin("Clínica", "100", 10, 1, null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya existe un plan con ese nombre."));
        comoAdmin(put("/api/admin/planes/" + basico), planAdmin("Clínica", "299", 30, 1, true)).andExpect(status().isConflict());
        comoAdmin(put("/api/admin/planes/9999"), planAdmin("Fantasma", "100", 10, 1, true)).andExpect(status().isNotFound());
    }

    @Test
    void cambiarElPrecioDeUnPlanNoDeberiaAlterarLosPeriodosExistentesNiElIngreso() throws Exception {
        comoAdmin(put("/api/admin/planes/" + profesional), planAdmin("Profesional", "649.00", 150, 3, true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.precioMensual").value(649.00));

        assertThat(jdbc.queryForList(
                        "SELECT DISTINCT precio_mensual FROM suscripciones WHERE consultorio_id = ? AND NOT es_prueba",
                        java.math.BigDecimal.class, c.nutriSalud().consultorioId()))
                .extracting(java.math.BigDecimal::intValue)
                .containsExactly(499);
        comoAdmin(get("/api/admin/resumen")).andExpect(jsonPath("$.ingresoMensualRecurrente").value(1697.00));
        comoAdmin(get("/api/admin/consultorios/" + c.nutriSalud().consultorioId()))
                .andExpect(jsonPath("$.suscripcion.plan.precioMensual").value(649.00));
    }

    @Test
    void noSePuedeDesactivarElUltimoPlanActivo() throws Exception {
        comoAdmin(put("/api/admin/planes/" + basico), planAdmin("Básico", "299.00", 30, 1, false)).andExpect(status().isOk()).andExpect(jsonPath("$.activo").value(false));
        comoAdmin(put("/api/admin/planes/" + clinica), planAdmin("Clínica", "899.00", null, null, false)).andExpect(status().isOk());

        comoAdmin(put("/api/admin/planes/" + profesional), planAdmin("Profesional", "499.00", 150, 3, false))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("No se puede desactivar el último plan activo."));
        comoAdmin(get("/api/admin/planes")).andExpect(jsonPath("$[?(@.nombre=='Profesional')].activo").value(true));
        // Reactivar uno sí se puede, y entonces ya se puede desactivar otro.
        comoAdmin(put("/api/admin/planes/" + clinica), planAdmin("Clínica", "899.00", null, null, true)).andExpect(status().isOk());
        comoAdmin(put("/api/admin/planes/" + profesional), planAdmin("Profesional", "499.00", 150, 3, false)).andExpect(status().isOk());
    }

    @Test
    void unPlanDesactivadoNoSeOfreceAlNutriologoPeroSusPeriodosSiguenVigentes() throws Exception {
        comoAdmin(put("/api/admin/planes/" + basico), planAdmin("Básico", "299.00", 30, 1, false)).andExpect(status().isOk());

        mockMvc.perform(ClienteApi.conSesion(get("/api/suscripcion/planes"), c.nutriSalud()))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].nombre", containsInAnyOrder("Profesional", "Clínica")));
        mockMvc.perform(ClienteApi.conSesion(get("/api/suscripcion"), c.vidaSana()))
                .andExpect(jsonPath("$.plan.nombre").value("Básico"))
                .andExpect(jsonPath("$.situacion").value("POR_VENCER"));
    }

    @Test
    void elPlanDeLaPruebaGratuitaNoSePuedeRenombrar() throws Exception {
        comoAdmin(put("/api/admin/planes/" + profesional), planAdmin("Pro", "499.00", 150, 3, true))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El plan de la prueba gratuita (Profesional) no se puede renombrar."));
        // El plan sigue llamándose así: los consultorios nuevos reciben su prueba por ese nombre.
        assertThat(jdbc.queryForObject("SELECT nombre FROM planes_suscripcion WHERE id = ?", String.class, profesional)).isEqualTo("Profesional");
    }

    // ---------- bitácora de administración ----------

    @Test
    void laBitacoraDeberiaMostrarSoloLasAccionesDeAdministracionYLasSolicitudesConSuDetalle() throws Exception {
        Long nutriSalud = c.nutriSalud().consultorioId();
        comoAdmin(post("/api/admin/consultorios/" + nutriSalud + "/pagos"), pago(profesional, 1, "499.00", "SPEI 8827331")).andExpect(status().isCreated());
        comoAdmin(post("/api/admin/consultorios/" + c.mitla().consultorioId() + "/cambio-plan"), Map.of("planId", clinica)).andExpect(status().isOk());
        comoAdmin(post("/api/admin/consultorios/" + c.vidaSana().consultorioId() + "/suspender"), Map.of("motivo", "Falta de pago")).andExpect(status().isOk());
        comoAdmin(post("/api/admin/consultorios/" + c.vidaSana().consultorioId() + "/reactivar")).andExpect(status().isOk());
        comoAdmin(put("/api/admin/planes/" + profesional), planAdmin("Profesional", "549.00", 200, 3, true)).andExpect(status().isOk());
        mockMvc.perform(ClienteApi.conSesion(post("/api/suscripcion/solicitudes"), c.alimenta())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("planId", basico))))
                .andExpect(status().isAccepted());

        String cuerpo = comoAdmin(get("/api/admin/bitacora?size=50")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<Map<String, Object>> filas = com.jayway.jsonpath.JsonPath.read(cuerpo, "$.contenido");

        assertThat(filas).extracting(f -> (String) f.get("accion")).contains(
                "ADMIN_LOGIN", "ADMIN_REGISTRAR_PAGO", "ADMIN_CAMBIAR_PLAN", "ADMIN_SUSPENDER", "ADMIN_REACTIVAR", "ADMIN_EDITAR_PLAN", "SOLICITUD_CAMBIO_PLAN");
        assertThat(filas).extracting(f -> (String) f.get("accion")).allMatch(a -> a.startsWith("ADMIN_") || a.equals("SOLICITUD_CAMBIO_PLAN"));
        assertThat(filas).filteredOn(f -> "ADMIN_REGISTRAR_PAGO".equals(f.get("accion")) && "NutriSalud".equals(f.get("consultorio")))
                .extracting(f -> (String) f.get("detalle"))
                .contains("Profesional · 1 mes · $499.00 · TRANSFERENCIA SPEI 8827331");
        assertThat(filas).filteredOn(f -> "ADMIN_CAMBIAR_PLAN".equals(f.get("accion")))
                .extracting(f -> (String) f.get("detalle"))
                .contains("Profesional → Clínica");
        assertThat(filas).filteredOn(f -> "ADMIN_SUSPENDER".equals(f.get("accion")))
                .extracting(f -> (String) f.get("detalle"))
                .contains("Falta de pago");
        assertThat(filas).filteredOn(f -> "ADMIN_EDITAR_PLAN".equals(f.get("accion")))
                .extracting(f -> (String) f.get("detalle"))
                .contains("Plan Profesional: precio $499.00 → $549.00; máx. pacientes 150 → 200");
        assertThat(filas).filteredOn(f -> "SOLICITUD_CAMBIO_PLAN".equals(f.get("accion")))
                .extracting(f -> (String) f.get("detalle"))
                .contains("Solicita el plan Básico (actual: Clínica)");
        assertThat(filas).filteredOn(f -> "ADMIN_REGISTRAR_PAGO".equals(f.get("accion")))
                .extracting(f -> f.get("administrador"))
                .containsOnly("Plataforma Admin");
    }

    @Test
    void laBitacoraNoDeberiaMostrarElLoginDeLosNutriologosNiAccionesClinicas() throws Exception {
        api.crearPaciente(c.nutriSalud(), "Paciente", "Bitácora");
        iniciarSesionWeb(c.alimenta()).andExpect(status().isOk());

        String cuerpo = comoAdmin(get("/api/admin/bitacora?size=100")).andReturn().getResponse().getContentAsString();

        assertThat(cuerpo).doesNotContain("\"LOGIN\"").doesNotContain("CREAR_PACIENTE").doesNotContain("CONSULTAR_EXPEDIENTE");
    }

    @Test
    void laBitacoraDeberiaIrDeLaMasRecienteALaMasAntiguaYPaginarse() throws Exception {
        for (int i = 0; i < 3; i++) {
            comoAdmin(post("/api/admin/consultorios/" + c.nutriSalud().consultorioId() + "/pagos"), pago(profesional, 1, "499", "SPEI orden " + i))
                    .andExpect(status().isCreated());
        }

        String cuerpo = comoAdmin(get("/api/admin/bitacora?size=2&page=0")).andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido", hasSize(2)))
                .andExpect(jsonPath("$.tamano").value(2))
                .andReturn().getResponse().getContentAsString();
        List<String> detalles = com.jayway.jsonpath.JsonPath.read(cuerpo, "$.contenido[*].detalle");
        assertThat(detalles.get(0)).endsWith("SPEI orden 2");
        assertThat(detalles.get(1)).endsWith("SPEI orden 1");
        comoAdmin(get("/api/admin/bitacora?size=2&page=1")).andExpect(jsonPath("$.contenido[0].detalle").value(
                org.hamcrest.Matchers.endsWith("SPEI orden 0")));
        comoAdmin(get("/api/admin/bitacora?size=0")).andExpect(status().isBadRequest());
        comoAdmin(get("/api/admin/bitacora?size=101")).andExpect(status().isBadRequest());
    }

    @Test
    void lasAccionesDeLaBitacoraDebenQuedarAunqueNoHayaDetalle() throws Exception {
        comoAdmin(post("/api/admin/consultorios/" + c.etla().consultorioId() + "/reactivar")).andExpect(status().isOk());

        String cuerpo = comoAdmin(get("/api/admin/bitacora?size=5")).andReturn().getResponse().getContentAsString();

        assertThat(cuerpo).contains("ADMIN_REACTIVAR").contains("Bienestar Etla");
    }

    // ---------- el administrador nunca ve datos de pacientes ----------

    @Test
    void ningunaRespuestaDelAdministradorDeberiaContenerNombresCorreosNiDatosDePacientes() throws Exception {
        // Ana López Ruiz es paciente de NutriSalud, con correo de contacto, cuenta en la app y un peso registrado.
        Long ana = mockMvcCrearPaciente("Ana", "López", "ruiz", "ana.lopez@correo.mx");
        SesionPaciente sesionAna = clientePaciente.activar(c.nutriSalud(), ana);
        mockMvc.perform(ClientePaciente.conSesion(
                        put("/api/paciente/registros/2026-11-08").contentType(MediaType.APPLICATION_JSON).content("{\"pesoKg\": 67.3}"), sesionAna))
                .andExpect(status().isOk());

        List<String> respuestas = new ArrayList<>();
        Long nutriSalud = c.nutriSalud().consultorioId();
        // Acciones que llenan la bitácora y cuyas respuestas también se revisan.
        respuestas.add(cuerpoDe(comoAdmin(post("/api/admin/consultorios/" + nutriSalud + "/pagos"), pago(profesional, 1, "499.00", "SPEI 8827331"))));
        respuestas.add(cuerpoDe(comoAdmin(post("/api/admin/consultorios/" + c.mitla().consultorioId() + "/cambio-plan"), Map.of("planId", clinica))));
        respuestas.add(cuerpoDe(comoAdmin(post("/api/admin/consultorios/" + c.vidaSana().consultorioId() + "/suspender"), Map.of("motivo", "Falta de pago"))));
        respuestas.add(cuerpoDe(comoAdmin(post("/api/admin/consultorios/" + c.vidaSana().consultorioId() + "/reactivar"))));
        respuestas.add(cuerpoDe(comoAdmin(post("/api/admin/planes"), planAdmin("Equipo", "649.00", 300, 5, null))));
        // Todas las lecturas.
        respuestas.add(cuerpoDe(comoAdmin(get("/api/admin/resumen"))));
        respuestas.add(cuerpoDe(comoAdmin(get("/api/admin/resumen/consultorios-por-mes?meses=12"))));
        respuestas.add(cuerpoDe(comoAdmin(get("/api/admin/consultorios?size=50"))));
        respuestas.add(cuerpoDe(comoAdmin(get("/api/admin/planes"))));
        respuestas.add(cuerpoDe(comoAdmin(get("/api/admin/bitacora?size=100"))));
        for (Sesion consultorio : List.of(c.nutriSalud(), c.mitla(), c.vidaSana(), c.alimenta(), c.nutriFit(), c.etla())) {
            respuestas.add(cuerpoDe(comoAdmin(get("/api/admin/consultorios/" + consultorio.consultorioId()))));
            respuestas.add(cuerpoDe(comoAdmin(get("/api/admin/consultorios/" + consultorio.consultorioId() + "/periodos"))));
        }

        String todo = String.join("\n", respuestas);
        assertThat(respuestas).as("respuestas revisadas").hasSizeGreaterThanOrEqualTo(22);
        for (String prohibido : List.of("Ana", "López", "ana.lopez@correo.mx", sesionAna.correo(), "Relleno", "67.3", "\"pacienteId\"")) {
            int posicion = todo.indexOf(prohibido);
            assertThat(posicion)
                    .as("«%s» no debe aparecer en ninguna respuesta del administrador (contexto: «%s»)", prohibido,
                            posicion < 0 ? "" : todo.substring(Math.max(0, posicion - 40), Math.min(todo.length(), posicion + 40)))
                    .isNegative();
        }
        // Control positivo: lo que sí puede ver (el responsable y su correo, para cobrar) sí aparece.
        assertThat(todo).contains("Laura Méndez", c.nutriSalud().correo(), "NutriSalud");
    }

    private Long mockMvcCrearPaciente(String nombre, String apellido, String segundoApellido, String correoDeContacto) throws Exception {
        String cuerpo = mockMvc.perform(ClienteApi.conSesion(post("/api/pacientes"), c.nutriSalud())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "nombre", nombre,
                                "primerApellido", apellido,
                                "segundoApellido", segundoApellido,
                                "fechaNacimiento", "1995-04-10",
                                "sexo", "F",
                                "emailContacto", correoDeContacto,
                                "consentimiento", true))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return ((Number) com.jayway.jsonpath.JsonPath.read(cuerpo, "$.id")).longValue();
    }

    private static String cuerpoDe(ResultActions resultado) throws Exception {
        return resultado.andReturn().getResponse().getContentAsString();
    }
}
