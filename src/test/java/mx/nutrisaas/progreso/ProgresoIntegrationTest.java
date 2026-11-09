package mx.nutrisaas.progreso;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.ClientePaciente;
import mx.nutrisaas.support.ClientePaciente.SesionPaciente;
import mx.nutrisaas.support.EnviadorCorreoDePrueba;
import mx.nutrisaas.support.PruebaDeIntegracion;
import mx.nutrisaas.support.RelojFijoConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Con «hoy» = lunes 15/03/2027 (reloj fijo) y la serie de peso de Ana López Ruiz. */
@PruebaDeIntegracion
@Import(RelojFijoConfig.class)
class ProgresoIntegrationTest {

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;
    private final ClientePaciente cliente;

    @Autowired
    ProgresoIntegrationTest(MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc, EnviadorCorreoDePrueba correo) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
        this.cliente = new ClientePaciente(mockMvc, json, correo);
    }

    private record Contexto(Sesion nutriologo, Long pacienteId, SesionPaciente paciente) {}

    private void consulta(Sesion nutriologo, Long pacienteId, String fecha, double peso) {
        Long id = jdbc.queryForObject(
                "INSERT INTO consultas (consultorio_id, paciente_id, nutriologo_id, fecha) VALUES (?, ?, ?, ?::timestamptz) RETURNING id",
                Long.class, nutriologo.consultorioId(), pacienteId, nutriologo.usuarioId(), fecha);
        jdbc.update("INSERT INTO mediciones (consulta_id, consultorio_id, peso_kg, talla_cm) VALUES (?, ?, ?, 162)",
                id, nutriologo.consultorioId(), peso);
    }

    private void registro(Sesion nutriologo, Long pacienteId, String fecha, double peso, Double cintura, String notas) {
        jdbc.update("INSERT INTO registros_progreso (consultorio_id, paciente_id, fecha, peso_kg, cintura_cm, notas) VALUES (?, ?, ?::date, ?, ?, ?)",
                nutriologo.consultorioId(), pacienteId, fecha, peso, cintura, notas);
    }

    /** La serie de los valores de prueba: 3 consultas del nutriólogo y 9 registros de Ana. */
    private Contexto anaConSuSerie(String consultorio) throws Exception {
        Sesion nutriologo = api.registrar(consultorio);
        Long ana = api.crearPaciente(nutriologo, "Ana", "López", "1995-04-10");
        consulta(nutriologo, ana, "2026-12-14T16:00:00Z", 72.4);
        registro(nutriologo, ana, "2026-12-22", 72.0, null, null);
        registro(nutriologo, ana, "2027-01-05", 71.2, null, null);
        registro(nutriologo, ana, "2027-01-12", 70.6, null, null);
        consulta(nutriologo, ana, "2027-01-18T16:00:00Z", 70.1);
        registro(nutriologo, ana, "2027-01-25", 69.8, null, null);
        registro(nutriologo, ana, "2027-02-01", 69.4, null, null);
        registro(nutriologo, ana, "2027-02-08", 69.0, null, null);
        consulta(nutriologo, ana, "2027-02-15T16:00:00Z", 68.5);
        registro(nutriologo, ana, "2027-02-22", 68.2, null, null);
        registro(nutriologo, ana, "2027-03-08", 67.6, null, null);
        registro(nutriologo, ana, "2027-03-15", 67.3, 78.0, "Después de caminar");
        return new Contexto(nutriologo, ana, cliente.activar(nutriologo, ana));
    }

    private ResultActions progreso(SesionPaciente sesion, String rango) throws Exception {
        String consulta = rango == null ? "" : "?rango=" + rango;
        return mockMvc.perform(ClientePaciente.conSesion(get("/api/paciente/progreso" + consulta), sesion));
    }

    // ---------- valores de prueba ----------

    @Test
    void todoDeberiaTraer12PuntosYUnCambioDeMenos5Punto1Kg() throws Exception {
        Contexto ana = anaConSuSerie("Progreso todo");

        progreso(ana.paciente(), "TODO")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rango").value("TODO"))
                .andExpect(jsonPath("$.desde").doesNotExist())
                .andExpect(jsonPath("$.puntos.length()").value(12))
                .andExpect(jsonPath("$.puntos[?(@.origen == 'CONSULTA')]", hasSize(3)))
                .andExpect(jsonPath("$.puntos[?(@.origen == 'PACIENTE')]", hasSize(9)))
                .andExpect(jsonPath("$.puntos[?(@.oculto == true)]").isEmpty())
                .andExpect(jsonPath("$.resumen.inicioKg").value(72.4))
                .andExpect(jsonPath("$.resumen.actualKg").value(67.3))
                .andExpect(jsonPath("$.resumen.cambioKg").value(-5.1))
                .andExpect(jsonPath("$.resumen.puntos").value(12))
                .andExpect(jsonPath("$.puntos[0].fecha").value("2026-12-14"))
                .andExpect(jsonPath("$.puntos[11].fecha").value("2027-03-15"))
                .andExpect(jsonPath("$.puntos[11].cinturaCm").value(78.0))
                .andExpect(jsonPath("$.puntos[11].notas").value("Después de caminar"));
    }

    @Test
    void unMesDesdeElQuinceDeFebreroDeberiaTraer4PuntosYMenos1Punto2Kg() throws Exception {
        Contexto ana = anaConSuSerie("Progreso mes");

        progreso(ana.paciente(), "MES")
                .andExpect(jsonPath("$.desde").value("2027-02-15"))
                .andExpect(jsonPath("$.puntos.length()").value(4))
                .andExpect(jsonPath("$.resumen.inicioKg").value(68.5))
                .andExpect(jsonPath("$.resumen.actualKg").value(67.3))
                .andExpect(jsonPath("$.resumen.cambioKg").value(-1.2))
                .andExpect(jsonPath("$.puntos[0].origen").value("CONSULTA"));
    }

    @Test
    void tresMesesDeberiaDejarFueraLaConsultaDeDiciembre() throws Exception {
        Contexto ana = anaConSuSerie("Progreso trimestre");

        progreso(ana.paciente(), "TRIMESTRE")
                .andExpect(jsonPath("$.desde").value("2026-12-15"))
                .andExpect(jsonPath("$.puntos.length()").value(11))
                .andExpect(jsonPath("$.resumen.inicioKg").value(72.0))
                .andExpect(jsonPath("$.resumen.cambioKg").value(-4.7));
    }

    @Test
    void sinRangoDeberiaUsarTodo() throws Exception {
        Contexto ana = anaConSuSerie("Progreso por defecto");

        progreso(ana.paciente(), null).andExpect(jsonPath("$.rango").value("TODO")).andExpect(jsonPath("$.puntos.length()").value(12));
    }

    @Test
    void unRangoDesconocidoDeberiaResponder400() throws Exception {
        Contexto ana = anaConSuSerie("Progreso rango malo");

        progreso(ana.paciente(), "AÑO").andExpect(status().isBadRequest());
    }

    // ---------- combinación de consultas y registros ----------

    @Test
    void siUnaConsultaYUnRegistroCaenElMismoDiaGanaLaConsultaYElRegistroVaOculto() throws Exception {
        Contexto ana = anaConSuSerie("Progreso mismo día");
        registro(ana.nutriologo(), ana.pacienteId(), "2027-01-18", 70.0, null, null);

        progreso(ana.paciente(), "TODO")
                .andExpect(jsonPath("$.puntos.length()").value(13))
                .andExpect(jsonPath("$.puntos[?(@.oculto == true)]", hasSize(1)))
                .andExpect(jsonPath("$.puntos[?(@.oculto == true)].origen").value("PACIENTE"))
                .andExpect(jsonPath("$.puntos[?(@.oculto == true)].pesoKg").value(70.0))
                .andExpect(jsonPath("$.puntos[?(@.fecha == '2027-01-18' && @.oculto == false)].origen").value("CONSULTA"))
                // El oculto no cuenta: la gráfica sigue con 12 puntos y el mismo cambio.
                .andExpect(jsonPath("$.resumen.puntos").value(12))
                .andExpect(jsonPath("$.resumen.cambioKg").value(-5.1));
    }

    @Test
    void conDosConsultasElMismoDiaGanaLaMasReciente() throws Exception {
        Contexto ana = anaConSuSerie("Progreso dos consultas");
        consulta(ana.nutriologo(), ana.pacienteId(), "2027-02-15T20:00:00Z", 68.3);

        progreso(ana.paciente(), "MES")
                .andExpect(jsonPath("$.puntos.length()").value(5))
                .andExpect(jsonPath("$.puntos[?(@.oculto == true)].pesoKg").value(68.5))
                .andExpect(jsonPath("$.resumen.inicioKg").value(68.3))
                .andExpect(jsonPath("$.resumen.puntos").value(4));
    }

    @Test
    void laFechaDeUnaConsultaDeberiaSerLaDelConsultorioNoLaDeUtc() throws Exception {
        Sesion nutriologo = api.registrar("Progreso medianoche");
        Long ana = api.crearPaciente(nutriologo, "Ana", "López", "1995-04-10");
        // 03:00 UTC del 10/03 son las 21:00 del 9/03 en Oaxaca.
        consulta(nutriologo, ana, "2027-03-10T03:00:00Z", 68.0);
        SesionPaciente sesion = cliente.activar(nutriologo, ana);

        progreso(sesion, "TODO").andExpect(jsonPath("$.puntos[0].fecha").value("2027-03-09"));
    }

    @Test
    void sinPuntosElResumenDeberiaSerNuloYLosPuntosUnaListaVacia() throws Exception {
        Sesion nutriologo = api.registrar("Progreso vacío");
        Long jorge = api.crearPaciente(nutriologo, "Jorge", "Santiago", "1990-05-20");
        SesionPaciente sesion = cliente.activar(nutriologo, jorge);

        progreso(sesion, "TODO")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumen").doesNotExist())
                .andExpect(jsonPath("$.puntos.length()").value(0));
    }

    @Test
    void unPuntoPosteriorAHoyNoDeberiaEntrarALaSerie() throws Exception {
        Contexto ana = anaConSuSerie("Progreso futuro");
        registro(ana.nutriologo(), ana.pacienteId(), "2027-03-20", 60.0, null, null);

        progreso(ana.paciente(), "TODO").andExpect(jsonPath("$.puntos.length()").value(12)).andExpect(jsonPath("$.resumen.actualKg").value(67.3));
    }

    // ---------- aislamiento y seguridad ----------

    @Test
    void unPacienteSoloDeberiaVerSuPropiaSerie() throws Exception {
        Contexto ana = anaConSuSerie("Progreso aislamiento");
        Long jorge = api.crearPaciente(ana.nutriologo(), "Jorge", "Santiago", "1990-05-20");
        registro(ana.nutriologo(), jorge, "2027-03-10", 80.0, null, null);
        SesionPaciente deJorge = cliente.activar(ana.nutriologo(), jorge);

        progreso(deJorge, "TODO")
                .andExpect(jsonPath("$.puntos.length()").value(1))
                .andExpect(jsonPath("$.puntos[0].pesoKg").value(80.0));
        progreso(ana.paciente(), "TODO").andExpect(jsonPath("$.puntos.length()").value(12));
    }

    @Test
    void elNutriologoDeberiaVerLaMismaSerieDeSuPaciente() throws Exception {
        Contexto ana = anaConSuSerie("Progreso nutriólogo");

        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes/" + ana.pacienteId() + "/progreso?rango=MES"), ana.nutriologo()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.puntos.length()").value(4))
                .andExpect(jsonPath("$.resumen.cambioKg").value(-1.2));
        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes/" + ana.pacienteId() + "/progreso"), ana.nutriologo()))
                .andExpect(jsonPath("$.puntos.length()").value(12))
                .andExpect(jsonPath("$.resumen.cambioKg").value(-5.1));
    }

    @Test
    void elNutriologoNoDeberiaVerElProgresoDePacientesDeOtroConsultorio() throws Exception {
        Contexto ana = anaConSuSerie("Progreso consultorio A");
        Sesion otro = api.registrar("Progreso consultorio B");

        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes/" + ana.pacienteId() + "/progreso"), otro))
                .andExpect(status().isNotFound());
    }

    @Test
    void cadaRolSoloDeberiaEntrarASuRuta() throws Exception {
        Contexto ana = anaConSuSerie("Progreso roles");

        mockMvc.perform(ClienteApi.conSesion(get("/api/paciente/progreso"), ana.nutriologo())).andExpect(status().isForbidden());
        mockMvc.perform(ClientePaciente.conSesion(get("/api/pacientes/" + ana.pacienteId() + "/progreso"), ana.paciente()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/paciente/progreso")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/pacientes/" + ana.pacienteId() + "/progreso")).andExpect(status().isUnauthorized());
    }

    @Test
    void unPacienteDadoDeBajaNoDeberiaVerSuProgreso() throws Exception {
        Contexto ana = anaConSuSerie("Progreso baja");
        mockMvc.perform(ClienteApi.conSesion(delete("/api/pacientes/" + ana.pacienteId()), ana.nutriologo())).andExpect(status().isNoContent());

        progreso(ana.paciente(), "TODO").andExpect(status().isForbidden());
    }
}
