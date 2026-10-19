package mx.nutrisaas.apppaciente;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Con «hoy» = lunes 15/03/2027 (reloj fijo) y los datos de Ana López Ruiz. */
@PruebaDeIntegracion
@Import(RelojFijoConfig.class)
class InicioPacienteIntegrationTest {

    private static final String ZONA_OAXACA = "America/Mexico_City";

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;
    private final ClientePaciente cliente;

    @Autowired
    InicioPacienteIntegrationTest(MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc, EnviadorCorreoDePrueba correo) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
        this.cliente = new ClientePaciente(mockMvc, json, correo);
    }

    // ---------- datos de partida ----------

    private ResultActions enviar(MockHttpServletRequestBuilder peticion, Sesion sesion, Object cuerpo) throws Exception {
        return mockMvc.perform(ClienteApi.conSesion(peticion, sesion).contentType(MediaType.APPLICATION_JSON).content(api.aJson(cuerpo)));
    }

    private ResultActions comoPaciente(String ruta, SesionPaciente sesion) throws Exception {
        return mockMvc.perform(ClientePaciente.conSesion(get(ruta), sesion));
    }

    private Long crearPaciente(Sesion nutriologo, String nombre) throws Exception {
        return api.crearPaciente(nutriologo, nombre, "López", "1995-04-10");
    }

    /** Una consulta con su medición en la fecha dada (la fecha de las consultas la pone la base, no el reloj). */
    private void insertarConsulta(Sesion nutriologo, Long pacienteId, String fecha, double peso) {
        Long consulta = jdbc.queryForObject(
                "INSERT INTO consultas (consultorio_id, paciente_id, nutriologo_id, fecha) VALUES (?, ?, ?, ?::timestamptz) RETURNING id",
                Long.class, nutriologo.consultorioId(), pacienteId, nutriologo.usuarioId(), fecha);
        jdbc.update("INSERT INTO mediciones (consulta_id, consultorio_id, peso_kg, talla_cm) VALUES (?, ?, ?, 162)",
                consulta, nutriologo.consultorioId(), peso);
    }

    private void insertarRegistro(Sesion nutriologo, Long pacienteId, String fecha, double peso) {
        jdbc.update("INSERT INTO registros_progreso (consultorio_id, paciente_id, fecha, peso_kg) VALUES (?, ?, ?::date, ?)",
                nutriologo.consultorioId(), pacienteId, fecha, peso);
    }

    private short subgrupo(String nombre) {
        return jdbc.queryForObject("SELECT id FROM subgrupos_alimento WHERE nombre = ?", Short.class, nombre);
    }

    private Long alimento(String nombre) {
        return jdbc.queryForObject("SELECT id FROM alimentos WHERE nombre = ? AND consultorio_id IS NULL", Long.class, nombre);
    }

    /** La distribución de Ana (1,607.5 kcal): desayuno 440, colación matutina 130, comida 550, vespertina 117.5 y cena 370. */
    private List<Map<String, Object>> celdasDeAna() {
        String[] tiempos = {"DESAYUNO", "COLACION_MATUTINA", "COMIDA", "COLACION_VESPERTINA", "CENA"};
        Object[][] filas = {
            {"Verduras", 1, 0, 2, 0, 1}, {"Frutas", 1, 1, 0, 0, 0}, {"Cereales sin grasa", 2, 0, 3, 0, 2},
            {"Leguminosas", 0, 0, 1, 0, 0}, {"Muy bajo aporte de grasa", 0, 0, 2, 0, 1},
            {"Moderado aporte de grasa", 1, 0, 0, 0, 1}, {"Leche descremada", 1, 0, 0, 0.5, 0},
            {"Aceites y grasas sin proteína", 1, 0, 2, 0, 2}, {"Aceites y grasas con proteína", 0, 1, 0, 1, 0}
        };
        List<Map<String, Object>> celdas = new ArrayList<>();
        for (Object[] fila : filas) {
            for (int i = 0; i < tiempos.length; i++) {
                celdas.add(Map.of("tiempoComida", tiempos[i], "subgrupoId", subgrupo((String) fila[0]),
                        "equivalentes", ((Number) fila[i + 1]).doubleValue()));
            }
        }
        return celdas;
    }

    private Map<String, Object> elemento(int dia, String tiempo, String alimento, double equivalentes) {
        return Map.of("diaSemana", dia, "tiempoComida", tiempo, "alimentoId", alimento(alimento), "equivalentes", equivalentes);
    }

    /** «Plan febrero 2027» de 1,600 kcal, vigente desde el 16/02/2027, con el menú del lunes y del martes. */
    private void planVigenteDeAna(Sesion nutriologo, Long ana) throws Exception {
        String cuerpo = enviar(post("/api/pacientes/" + ana + "/planes"), nutriologo, Map.of("nombre", "Plan febrero 2027"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Long plan = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
        enviar(put("/api/planes/" + plan), nutriologo, Map.of(
                        "nombre", "Plan febrero 2027", "formulaGeb", "MIFFLIN_ST_JEOR", "factorActividad", 1.55,
                        "kcalObjetivo", 1600, "proteinaPct", 20, "lipidosPct", 30))
                .andExpect(status().isOk());
        enviar(put("/api/planes/" + plan + "/distribucion"), nutriologo, Map.of("celdas", celdasDeAna())).andExpect(status().isOk());
        enviar(put("/api/planes/" + plan + "/menu"), nutriologo, Map.of("elementos", List.of(
                        elemento(1, "DESAYUNO", "Huevo entero", 1),
                        elemento(1, "DESAYUNO", "Tortilla de maíz", 2),
                        elemento(1, "DESAYUNO", "Jitomate", 1),
                        elemento(1, "COLACION_MATUTINA", "Manzana", 1),
                        elemento(1, "COLACION_MATUTINA", "Almendras", 1),
                        elemento(2, "COMIDA", "Frijoles cocidos", 1))))
                .andExpect(status().isOk());
        enviar(post("/api/planes/" + plan + "/activar"), nutriologo, Map.of("desde", "2027-03-15")).andExpect(status().isOk());
        jdbc.update("UPDATE planes_alimentacion SET vigente_desde = '2027-02-16' WHERE id = ?", plan);
    }

    private void insertarCita(Sesion nutriologo, Long pacienteId, Long nutriologoId, String inicio, String fin, String estado) {
        jdbc.update("INSERT INTO citas (consultorio_id, paciente_id, nutriologo_id, inicio, fin, estado) "
                        + "VALUES (?, ?, ?, ?::timestamptz, ?::timestamptz, ?)",
                nutriologo.consultorioId(), pacienteId, nutriologoId, inicio, fin, estado);
    }

    // ---------- /api/paciente/yo ----------

    @Test
    void yoDeberiaTraerElPacienteSuNutriologoSuConsultorioYSuConsentimiento() throws Exception {
        Sesion nutriologo = api.registrar("NutriSalud");
        jdbc.update("UPDATE consultorios SET telefono = '9511002030', direccion = 'Calle Macedonio Alcalá 100, Centro' WHERE id = ?",
                nutriologo.consultorioId());
        Long ana = crearPaciente(nutriologo, "Ana");
        SesionPaciente sesion = cliente.activar(nutriologo, ana);

        comoPaciente("/api/paciente/yo", sesion)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paciente.id").value(ana))
                .andExpect(jsonPath("$.paciente.nombre").value("Ana"))
                .andExpect(jsonPath("$.paciente.nombreCompleto").value("Ana López"))
                .andExpect(jsonPath("$.paciente.email").value(sesion.correo()))
                .andExpect(jsonPath("$.nutriologo.nombreCompleto").value("Laura Méndez"))
                .andExpect(jsonPath("$.consultorio.nombre").value("NutriSalud"))
                .andExpect(jsonPath("$.consultorio.telefono").value("9511002030"))
                .andExpect(jsonPath("$.consultorio.direccion").value("Calle Macedonio Alcalá 100, Centro"))
                .andExpect(jsonPath("$.consultorio.zonaHoraria").value(ZONA_OAXACA))
                .andExpect(jsonPath("$.consentimiento.version").value("1.0"))
                .andExpect(jsonPath("$.consentimiento.otorgadoEn").isNotEmpty());
    }

    @Test
    void laNutriologaDelPerfilDeberiaSerLaDeSuCitaMasRecienteYNoLaResponsable() throws Exception {
        Sesion responsable = api.registrar("NutriSalud dos nutriólogas");
        Long otra = api.agregarNutriologo(jdbc, responsable, "Marta");
        Long ana = crearPaciente(responsable, "Ana");
        insertarCita(responsable, ana, otra, "2027-03-10T16:00:00Z", "2027-03-10T16:45:00Z", "ATENDIDA");
        SesionPaciente sesion = cliente.activar(responsable, ana);

        comoPaciente("/api/paciente/yo", sesion)
                .andExpect(jsonPath("$.nutriologo.nombreCompleto").value("Marta Prueba"));
    }

    @Test
    void yoSinConsentimientoVigenteDeberiaDevolverloNulo() throws Exception {
        Sesion nutriologo = api.registrar("Perfil sin consentimiento");
        Long ana = crearPaciente(nutriologo, "Ana");
        jdbc.update("UPDATE consentimientos_privacidad SET revocado_en = now() WHERE paciente_id = ?", ana);
        SesionPaciente sesion = cliente.activar(nutriologo, ana);

        comoPaciente("/api/paciente/yo", sesion).andExpect(jsonPath("$.consentimiento").doesNotExist());
    }

    // ---------- /api/paciente/inicio ----------

    @Test
    void elInicioDeAnaDeberiaTraerCitaMenuDeHoyYUltimoPeso() throws Exception {
        Sesion nutriologo = api.registrar("NutriSalud");
        Long ana = crearPaciente(nutriologo, "Ana");
        insertarConsulta(nutriologo, ana, "2027-02-15T16:00:00Z", 68.5);
        planVigenteDeAna(nutriologo, ana);
        insertarCita(nutriologo, ana, nutriologo.usuarioId(), "2027-03-18T16:00:00Z", "2027-03-18T16:45:00Z", "PROGRAMADA");
        insertarRegistro(nutriologo, ana, "2027-03-15", 67.3);
        SesionPaciente sesion = cliente.activar(nutriologo, ana);

        comoPaciente("/api/paciente/inicio", sesion)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Ana"))
                .andExpect(jsonPath("$.hoy").value("2027-03-15"))
                .andExpect(jsonPath("$.zonaHoraria").value(ZONA_OAXACA))
                // Jueves 18/03 a las 10:00 en Oaxaca
                .andExpect(jsonPath("$.proximaCita.inicio").value("2027-03-18T16:00:00Z"))
                .andExpect(jsonPath("$.proximaCita.fin").value("2027-03-18T16:45:00Z"))
                .andExpect(jsonPath("$.proximaCita.nutriologo").value("Laura Méndez"))
                .andExpect(jsonPath("$.proximaCita.consultorio").value("NutriSalud"))
                .andExpect(jsonPath("$.menuHoy.plan").value("Plan febrero 2027"))
                .andExpect(jsonPath("$.menuHoy.kcalObjetivo").value(1600.0))
                .andExpect(jsonPath("$.menuHoy.diaSemana").value(1))
                .andExpect(jsonPath("$.menuHoy.tiempos.length()").value(2))
                .andExpect(jsonPath("$.menuHoy.tiempos[0].tiempoComida").value("DESAYUNO"))
                .andExpect(jsonPath("$.menuHoy.tiempos[0].nombre").value("Desayuno"))
                .andExpect(jsonPath("$.menuHoy.tiempos[0].kcal").value(440.0))
                .andExpect(jsonPath("$.menuHoy.tiempos[0].resumen").value("Huevo entero, Jitomate y Tortilla de maíz"))
                .andExpect(jsonPath("$.menuHoy.tiempos[1].tiempoComida").value("COLACION_MATUTINA"))
                .andExpect(jsonPath("$.menuHoy.tiempos[1].kcal").value(130.0))
                .andExpect(jsonPath("$.menuHoy.tiempos[1].resumen").value("Almendras y Manzana"))
                .andExpect(jsonPath("$.ultimoPeso.pesoKg").value(67.3))
                .andExpect(jsonPath("$.ultimoPeso.fecha").value("2027-03-15"))
                .andExpect(jsonPath("$.ultimoPeso.origen").value("PACIENTE"))
                .andExpect(jsonPath("$.avisosSinLeer").value(0));
    }

    @Test
    void sinCitaSinPlanYSinPesosDeberiaDevolverNulos() throws Exception {
        Sesion nutriologo = api.registrar("Inicio vacío");
        Long jorge = crearPaciente(nutriologo, "Jorge");
        SesionPaciente sesion = cliente.activar(nutriologo, jorge);

        comoPaciente("/api/paciente/inicio", sesion)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Jorge"))
                .andExpect(jsonPath("$.proximaCita").doesNotExist())
                .andExpect(jsonPath("$.menuHoy").doesNotExist())
                .andExpect(jsonPath("$.ultimoPeso").doesNotExist())
                .andExpect(jsonPath("$.avisosSinLeer").value(0));
    }

    @Test
    void laProximaCitaDeberiaIgnorarLasCanceladasLasAtendidasYLasYaTerminadas() throws Exception {
        Sesion nutriologo = api.registrar("Inicio citas");
        Long ana = crearPaciente(nutriologo, "Ana");
        Long id = nutriologo.usuarioId();
        insertarCita(nutriologo, ana, id, "2027-03-15T14:00:00Z", "2027-03-15T14:45:00Z", "PROGRAMADA"); // ya terminó (hoy a las 8:00)
        insertarCita(nutriologo, ana, id, "2027-03-16T16:00:00Z", "2027-03-16T16:45:00Z", "CANCELADA");
        insertarCita(nutriologo, ana, id, "2027-03-17T16:00:00Z", "2027-03-17T16:45:00Z", "ATENDIDA");
        insertarCita(nutriologo, ana, id, "2027-03-25T17:00:00Z", "2027-03-25T17:45:00Z", "CONFIRMADA");
        insertarCita(nutriologo, ana, id, "2027-03-22T17:00:00Z", "2027-03-22T17:45:00Z", "PROGRAMADA");
        SesionPaciente sesion = cliente.activar(nutriologo, ana);

        comoPaciente("/api/paciente/inicio", sesion)
                .andExpect(jsonPath("$.proximaCita.inicio").value("2027-03-22T17:00:00Z"));
    }

    @Test
    void unaCitaEnCursoDeberiaSeguirSiendoLaProxima() throws Exception {
        Sesion nutriologo = api.registrar("Inicio cita en curso");
        Long ana = crearPaciente(nutriologo, "Ana");
        insertarCita(nutriologo, ana, nutriologo.usuarioId(), "2027-03-15T15:30:00Z", "2027-03-15T16:15:00Z", "CONFIRMADA");
        SesionPaciente sesion = cliente.activar(nutriologo, ana);

        comoPaciente("/api/paciente/inicio", sesion)
                .andExpect(jsonPath("$.proximaCita.inicio").value("2027-03-15T15:30:00Z"));
    }

    @Test
    void hoyDeberiaCalcularseEnLaZonaDelConsultorioYNoEnLaDelServidor() throws Exception {
        Sesion nutriologo = api.registrar("Inicio zona");
        Long ana = crearPaciente(nutriologo, "Ana");
        insertarConsulta(nutriologo, ana, "2027-02-15T16:00:00Z", 68.5);
        planVigenteDeAna(nutriologo, ana);
        SesionPaciente sesion = cliente.activar(nutriologo, ana);
        // 16:00 UTC del lunes 15 ya es el martes 16 a la 1:00 en Tokio: toca el menú del martes.
        jdbc.update("UPDATE consultorios SET zona_horaria = 'Asia/Tokyo' WHERE id = ?", nutriologo.consultorioId());

        comoPaciente("/api/paciente/inicio", sesion)
                .andExpect(jsonPath("$.hoy").value("2027-03-16"))
                .andExpect(jsonPath("$.zonaHoraria").value("Asia/Tokyo"))
                .andExpect(jsonPath("$.menuHoy.diaSemana").value(2))
                .andExpect(jsonPath("$.menuHoy.tiempos.length()").value(1))
                .andExpect(jsonPath("$.menuHoy.tiempos[0].tiempoComida").value("COMIDA"))
                .andExpect(jsonPath("$.menuHoy.tiempos[0].resumen").value("Frijoles cocidos"));
    }

    @Test
    void unPlanNoVigenteTodaviaOYaVencidoNoDeberiaMostrarseComoMenuDeHoy() throws Exception {
        Sesion nutriologo = api.registrar("Inicio planes");
        Long ana = crearPaciente(nutriologo, "Ana");
        insertarConsulta(nutriologo, ana, "2027-02-15T16:00:00Z", 68.5);
        planVigenteDeAna(nutriologo, ana);
        SesionPaciente sesion = cliente.activar(nutriologo, ana);

        jdbc.update("UPDATE planes_alimentacion SET vigente_desde = '2027-03-16' WHERE paciente_id = ?", ana);
        comoPaciente("/api/paciente/inicio", sesion).andExpect(jsonPath("$.menuHoy").doesNotExist());
        jdbc.update("UPDATE planes_alimentacion SET vigente_desde = '2027-02-01', vigente_hasta = '2027-03-14' WHERE paciente_id = ?", ana);
        comoPaciente("/api/paciente/inicio", sesion).andExpect(jsonPath("$.menuHoy").doesNotExist());
    }

    @Test
    void elUltimoPesoDeberiaSerElMasRecienteYEnUnEmpateElDelPaciente() throws Exception {
        Sesion nutriologo = api.registrar("Inicio pesos");
        Long ana = crearPaciente(nutriologo, "Ana");
        insertarConsulta(nutriologo, ana, "2027-02-15T16:00:00Z", 68.5);
        SesionPaciente sesion = cliente.activar(nutriologo, ana);
        comoPaciente("/api/paciente/inicio", sesion)
                .andExpect(jsonPath("$.ultimoPeso.pesoKg").value(68.5))
                .andExpect(jsonPath("$.ultimoPeso.origen").value("CONSULTA"));

        insertarRegistro(nutriologo, ana, "2027-02-22", 68.2);
        comoPaciente("/api/paciente/inicio", sesion)
                .andExpect(jsonPath("$.ultimoPeso.pesoKg").value(68.2))
                .andExpect(jsonPath("$.ultimoPeso.fecha").value("2027-02-22"))
                .andExpect(jsonPath("$.ultimoPeso.origen").value("PACIENTE"));

        // Una consulta posterior al último registro gana; en el mismo día, el registro del paciente.
        insertarConsulta(nutriologo, ana, "2027-03-01T16:00:00Z", 67.9);
        comoPaciente("/api/paciente/inicio", sesion)
                .andExpect(jsonPath("$.ultimoPeso.pesoKg").value(67.9))
                .andExpect(jsonPath("$.ultimoPeso.origen").value("CONSULTA"));
        insertarRegistro(nutriologo, ana, "2027-03-01", 67.8);
        comoPaciente("/api/paciente/inicio", sesion)
                .andExpect(jsonPath("$.ultimoPeso.pesoKg").value(67.8))
                .andExpect(jsonPath("$.ultimoPeso.origen").value("PACIENTE"));
    }

    @Test
    void laFechaDeUnaConsultaCercaDeLaMedianocheDeberiaSerLaDelConsultorio() throws Exception {
        Sesion nutriologo = api.registrar("Inicio medianoche");
        Long ana = crearPaciente(nutriologo, "Ana");
        // 03:00 UTC del 10/03 son las 21:00 del 9/03 en Oaxaca.
        insertarConsulta(nutriologo, ana, "2027-03-10T03:00:00Z", 68.0);
        SesionPaciente sesion = cliente.activar(nutriologo, ana);

        comoPaciente("/api/paciente/inicio", sesion).andExpect(jsonPath("$.ultimoPeso.fecha").value("2027-03-09"));
    }

    // ---------- seguridad ----------

    @Test
    void unNutriologoNoDeberiaEntrarALasRutasDelPaciente() throws Exception {
        Sesion nutriologo = api.registrar("Inicio seguridad nutriólogo");

        for (String ruta : new String[] {"/api/paciente/yo", "/api/paciente/inicio"}) {
            mockMvc.perform(ClienteApi.conSesion(get(ruta), nutriologo)).andExpect(status().isForbidden());
        }
    }

    @Test
    void sinSesionLasRutasDelPacienteDeberianResponder401() throws Exception {
        for (String ruta : new String[] {"/api/paciente/yo", "/api/paciente/inicio"}) {
            mockMvc.perform(get(ruta)).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void cadaPacienteSoloDeberiaVerSusPropiosDatosAunqueSeanDelMismoConsultorio() throws Exception {
        Sesion nutriologo = api.registrar("Inicio aislamiento");
        Long ana = crearPaciente(nutriologo, "Ana");
        Long jorge = crearPaciente(nutriologo, "Jorge");
        insertarCita(nutriologo, ana, nutriologo.usuarioId(), "2027-03-18T16:00:00Z", "2027-03-18T16:45:00Z", "PROGRAMADA");
        insertarRegistro(nutriologo, ana, "2027-03-15", 67.3);
        SesionPaciente deAna = cliente.activar(nutriologo, ana);
        SesionPaciente deJorge = cliente.activar(nutriologo, jorge);

        comoPaciente("/api/paciente/yo", deAna).andExpect(jsonPath("$.paciente.id").value(ana));
        comoPaciente("/api/paciente/yo", deJorge).andExpect(jsonPath("$.paciente.id").value(jorge));
        comoPaciente("/api/paciente/inicio", deJorge)
                .andExpect(jsonPath("$.nombre").value("Jorge"))
                .andExpect(jsonPath("$.proximaCita").doesNotExist())
                .andExpect(jsonPath("$.ultimoPeso").doesNotExist());
        comoPaciente("/api/paciente/inicio", deAna).andExpect(jsonPath("$.proximaCita").exists());
    }

    @Test
    void lasRutasDelPacienteNoDeberianAceptarUnIdentificadorEnLaPeticion() throws Exception {
        Sesion nutriologo = api.registrar("Inicio sin id");
        Long ana = crearPaciente(nutriologo, "Ana");
        Long jorge = crearPaciente(nutriologo, "Jorge");
        SesionPaciente deAna = cliente.activar(nutriologo, ana);

        // Un parámetro pacienteId se ignora: el paciente sale solo del token.
        mockMvc.perform(ClientePaciente.conSesion(get("/api/paciente/yo").param("pacienteId", String.valueOf(jorge)), deAna))
                .andExpect(jsonPath("$.paciente.id").value(ana));
        mockMvc.perform(ClientePaciente.conSesion(get("/api/paciente/" + jorge + "/inicio"), deAna))
                .andExpect(status().isNotFound());
    }

    @Test
    void unPacienteDadoDeBajaDeberiaPerderElAccesoAlPerfilYAlInicio() throws Exception {
        Sesion nutriologo = api.registrar("Inicio baja");
        Long ana = crearPaciente(nutriologo, "Ana");
        SesionPaciente sesion = cliente.activar(nutriologo, ana);
        mockMvc.perform(ClienteApi.conSesion(delete("/api/pacientes/" + ana), nutriologo)).andExpect(status().isNoContent());

        comoPaciente("/api/paciente/yo", sesion).andExpect(status().isForbidden());
        comoPaciente("/api/paciente/inicio", sesion).andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM pacientes WHERE id = ? AND fecha_baja IS NOT NULL", Integer.class, ana)).isEqualTo(1);
    }
}
