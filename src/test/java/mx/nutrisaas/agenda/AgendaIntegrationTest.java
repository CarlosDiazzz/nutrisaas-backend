package mx.nutrisaas.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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
class AgendaIntegrationTest {

    // 16:00Z = 10:00 en la Ciudad de México (UTC−6, sin horario de verano).
    private static final String DIA = "2030-01-07";

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;

    @Autowired
    AgendaIntegrationTest(MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
    }

    private static String utc(String hora) {
        return DIA + "T" + hora + ":00Z";
    }

    private ResultActions agendar(Sesion sesion, Long pacienteId, String inicio, String fin) throws Exception {
        return mockMvc.perform(ClienteApi.conSesion(post("/api/citas"), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(Map.of("pacienteId", pacienteId, "inicio", inicio, "fin", fin, "motivo", "Seguimiento"))));
    }

    private ResultActions cambiarEstado(Sesion sesion, Long citaId, String estado) throws Exception {
        return mockMvc.perform(ClienteApi.conSesion(patch("/api/citas/" + citaId + "/estado"), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"" + estado + "\"}"));
    }

    private ResultActions reprogramar(Sesion sesion, Long citaId, String inicio, String fin) throws Exception {
        return mockMvc.perform(ClienteApi.conSesion(put("/api/citas/" + citaId), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(Map.of("inicio", inicio, "fin", fin))));
    }

    private ResultActions listar(Sesion sesion, String parametros) throws Exception {
        return mockMvc.perform(ClienteApi.conSesion(get("/api/citas?" + parametros), sesion));
    }

    @Test
    void deberiaAgendarUnaCitaConElNombreDelPacienteYSuEstadoInicial() throws Exception {
        Sesion sesion = api.registrar("Agenda");
        Long paciente = api.crearPaciente(sesion, "Jorge", "Santiago");

        agendar(sesion, paciente, utc("16:00"), utc("16:45"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pacienteNombre").value("Jorge Santiago"))
                .andExpect(jsonPath("$.estado").value("PROGRAMADA"))
                .andExpect(jsonPath("$.nutriologoId").value(sesion.usuarioId()))
                .andExpect(jsonPath("$.recordatorioEnviado").value(false));
    }

    @Test
    void deberiaResponder409ConElPacienteConQuienSeEmpalmaYSuHorario() throws Exception {
        Sesion sesion = api.registrar("Empalme");
        Long daniel = api.crearPaciente(sesion, "Daniel", "Ramírez");
        Long ana = api.crearPaciente(sesion, "Ana", "López");
        agendar(sesion, daniel, utc("16:00"), utc("16:45")).andExpect(status().isCreated());

        agendar(sesion, ana, utc("16:15"), utc("17:00"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail")
                        .value("El horario se empalma con la cita de Daniel Ramírez (10:00 – 10:45). Elige otro horario."));
    }

    @Test
    void deberiaPermitirCitasContiguasQueSoloSeTocanEnElBorde() throws Exception {
        Sesion sesion = api.registrar("Contiguas");
        Long paciente = api.crearPaciente(sesion, "Ana", "López");

        agendar(sesion, paciente, utc("16:00"), utc("16:45")).andExpect(status().isCreated());
        agendar(sesion, paciente, utc("16:45"), utc("17:30")).andExpect(status().isCreated());
    }

    @Test
    void dosNutriologosDelMismoConsultorioPuedenTenerCitasALaMismaHora() throws Exception {
        Sesion sesion = api.registrar("Dos nutriologos");
        Long otroNutriologo = api.agregarNutriologo(jdbc, sesion, "Carlos");
        Long ana = api.crearPaciente(sesion, "Ana", "López");
        Long jorge = api.crearPaciente(sesion, "Jorge", "Santiago");
        agendar(sesion, ana, utc("16:00"), utc("16:45")).andExpect(status().isCreated());

        mockMvc.perform(ClienteApi.conSesion(post("/api/citas"), sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of(
                                "pacienteId", jorge, "nutriologoId", otroNutriologo,
                                "inicio", utc("16:00"), "fin", utc("16:45")))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nutriologoId").value(otroNutriologo));
    }

    @Test
    void deberiaResponder404SiElNutriologoEsDeOtroConsultorio() throws Exception {
        Sesion a = api.registrar("Nutriologo ajeno A");
        Sesion b = api.registrar("Nutriologo ajeno B");
        Long paciente = api.crearPaciente(a, "Ana", "López");

        mockMvc.perform(ClienteApi.conSesion(post("/api/citas"), a)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of(
                                "pacienteId", paciente, "nutriologoId", b.usuarioId(),
                                "inicio", utc("16:00"), "fin", utc("16:45")))))
                .andExpect(status().isNotFound());
    }

    @Test
    void unaCitaCanceladaLiberaElHorario() throws Exception {
        Sesion sesion = api.registrar("Cancelada libera");
        Long ana = api.crearPaciente(sesion, "Ana", "López");
        Long jorge = api.crearPaciente(sesion, "Jorge", "Santiago");
        Long cita = api.crearCita(sesion, ana, utc("16:00"), utc("16:45"));
        agendar(sesion, jorge, utc("16:00"), utc("16:45")).andExpect(status().isConflict());

        cambiarEstado(sesion, cita, "CANCELADA").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("CANCELADA"));

        agendar(sesion, jorge, utc("16:00"), utc("16:45")).andExpect(status().isCreated());
    }

    @Test
    void deberiaResponder422CuandoLaCitaTerminaAntesDeEmpezarODuraMasDe8Horas() throws Exception {
        Sesion sesion = api.registrar("Horarios invalidos");
        Long paciente = api.crearPaciente(sesion, "Ana", "López");

        agendar(sesion, paciente, utc("17:00"), utc("16:00")).andExpect(status().isUnprocessableEntity());
        agendar(sesion, paciente, utc("17:00"), utc("17:00")).andExpect(status().isUnprocessableEntity());
        agendar(sesion, paciente, utc("08:00"), utc("17:00")).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void deberiaResponder422AlAgendarAUnPacienteDadoDeBaja() throws Exception {
        Sesion sesion = api.registrar("Paciente de baja");
        Long paciente = api.crearPaciente(sesion, "Ana", "López");
        mockMvc.perform(ClienteApi.conSesion(delete("/api/pacientes/" + paciente), sesion));

        agendar(sesion, paciente, utc("16:00"), utc("16:45")).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void deberiaResponder400SiFaltanLosCamposObligatorios() throws Exception {
        Sesion sesion = api.registrar("Campos de cita");

        mockMvc.perform(ClienteApi.conSesion(post("/api/citas"), sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.length()").value(3));
    }

    @Test
    void deberiaSeguirLasTransicionesDeEstadoYRechazarLasDemasConConflicto() throws Exception {
        Sesion sesion = api.registrar("Transiciones");
        Long paciente = api.crearPaciente(sesion, "Ana", "López");
        Long cita = api.crearCita(sesion, paciente, utc("16:00"), utc("16:45"));

        cambiarEstado(sesion, cita, "CONFIRMADA").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("CONFIRMADA"));
        cambiarEstado(sesion, cita, "CONFIRMADA").andExpect(status().isConflict());
        cambiarEstado(sesion, cita, "NO_ASISTIO").andExpect(status().isOk());
        cambiarEstado(sesion, cita, "CANCELADA").andExpect(status().isConflict());
        cambiarEstado(sesion, cita, "CONFIRMADA")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("marcada como no asistió")));
    }

    @Test
    void noDeberiaPermitirPedirATENDIDAPorLaApi() throws Exception {
        Sesion sesion = api.registrar("Atendida directa");
        Long paciente = api.crearPaciente(sesion, "Ana", "López");
        Long cita = api.crearCita(sesion, paciente, utc("16:00"), utc("16:45"));

        cambiarEstado(sesion, cita, "ATENDIDA").andExpect(status().isBadRequest());
        cambiarEstado(sesion, cita, "INVENTADO").andExpect(status().isBadRequest());
    }

    @Test
    void deberiaReprogramarCambiandoSoloElHorarioYReiniciandoElRecordatorio() throws Exception {
        Sesion sesion = api.registrar("Reprogramar");
        Long paciente = api.crearPaciente(sesion, "Ana", "López");
        Long cita = api.crearCita(sesion, paciente, utc("16:00"), utc("16:45"));
        jdbc.update("UPDATE citas SET recordatorio_enviado_en = now() WHERE id = ?", cita);

        // Moverla 15 minutos se empalma consigo misma, y eso no debe contar como choque.
        reprogramar(sesion, cita, utc("16:15"), utc("17:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inicio").value(utc("16:15")))
                .andExpect(jsonPath("$.estado").value("PROGRAMADA"))
                .andExpect(jsonPath("$.recordatorioEnviado").value(false));
    }

    @Test
    void deberiaResponder409AlReprogramarSobreOtraCitaOUnaCitaTerminada() throws Exception {
        Sesion sesion = api.registrar("Reprogramar conflictos");
        Long ana = api.crearPaciente(sesion, "Ana", "López");
        Long jorge = api.crearPaciente(sesion, "Jorge", "Santiago");
        Long primera = api.crearCita(sesion, ana, utc("16:00"), utc("16:45"));
        Long segunda = api.crearCita(sesion, jorge, utc("18:00"), utc("18:45"));

        reprogramar(sesion, segunda, utc("16:30"), utc("17:15"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("Ana López")));

        cambiarEstado(sesion, primera, "CANCELADA");
        reprogramar(sesion, primera, utc("19:00"), utc("19:45")).andExpect(status().isConflict());
    }

    @Test
    void deberiaListarSoloLasCitasDelRangoDelNutriologoAutenticadoPorOrden() throws Exception {
        Sesion sesion = api.registrar("Listado");
        Long otroNutriologo = api.agregarNutriologo(jdbc, sesion, "Carlos");
        Long ana = api.crearPaciente(sesion, "Ana", "López");
        api.crearCita(sesion, ana, utc("18:00"), utc("18:45"));
        api.crearCita(sesion, ana, utc("16:00"), utc("16:45"));
        api.crearCita(sesion, ana, "2030-01-09T16:00:00Z", "2030-01-09T16:45:00Z");
        mockMvc.perform(ClienteApi.conSesion(post("/api/citas"), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(Map.of("pacienteId", ana, "nutriologoId", otroNutriologo, "inicio", utc("20:00"), "fin", utc("20:45")))));

        listar(sesion, "desde=" + utc("00:00") + "&hasta=2030-01-08T00:00:00Z")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].inicio").value(utc("16:00")))
                .andExpect(jsonPath("$[1].inicio").value(utc("18:00")));
        listar(sesion, "desde=" + utc("00:00") + "&hasta=2030-01-08T00:00:00Z&nutriologoId=" + otroNutriologo)
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void deberiaListarLasCitasDeUnPacienteDeTodosLosNutriologos() throws Exception {
        Sesion sesion = api.registrar("Citas del paciente");
        Long otroNutriologo = api.agregarNutriologo(jdbc, sesion, "Carlos");
        Long ana = api.crearPaciente(sesion, "Ana", "López");
        api.crearCita(sesion, ana, utc("16:00"), utc("16:45"));
        mockMvc.perform(ClienteApi.conSesion(post("/api/citas"), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(Map.of("pacienteId", ana, "nutriologoId", otroNutriologo, "inicio", utc("20:00"), "fin", utc("20:45")))));

        listar(sesion, "desde=" + utc("00:00") + "&hasta=2030-01-08T00:00:00Z&pacienteId=" + ana)
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void deberiaIncluirUnaCitaQueEmpiezaAntesDelRangoPeroTerminaDentro() throws Exception {
        Sesion sesion = api.registrar("Borde del rango");
        Long ana = api.crearPaciente(sesion, "Ana", "López");
        api.crearCita(sesion, ana, utc("15:30"), utc("16:30"));

        listar(sesion, "desde=" + utc("16:00") + "&hasta=" + utc("23:00")).andExpect(jsonPath("$.length()").value(1));
        listar(sesion, "desde=" + utc("16:30") + "&hasta=" + utc("23:00")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void deberiaResponder422ConUnRangoInvalidoOMayorA93Dias() throws Exception {
        Sesion sesion = api.registrar("Rangos");

        listar(sesion, "desde=" + utc("10:00") + "&hasta=" + utc("09:00")).andExpect(status().isUnprocessableEntity());
        listar(sesion, "desde=2030-01-01T00:00:00Z&hasta=2030-06-01T00:00:00Z").andExpect(status().isUnprocessableEntity());
        listar(sesion, "desde=2030-01-01T00:00:00Z").andExpect(status().isBadRequest());
    }

    @Test
    void noDeberiaVerNiModificarLasCitasDeOtroConsultorio() throws Exception {
        Sesion a = api.registrar("Citas A");
        Sesion b = api.registrar("Citas B");
        Long pacienteDeB = api.crearPaciente(b, "Paciente", "Privado");
        Long citaDeB = api.crearCita(b, pacienteDeB, utc("16:00"), utc("16:45"));

        listar(a, "desde=" + utc("00:00") + "&hasta=2030-01-08T00:00:00Z").andExpect(jsonPath("$.length()").value(0));
        listar(a, "desde=" + utc("00:00") + "&hasta=2030-01-08T00:00:00Z&pacienteId=" + pacienteDeB)
                .andExpect(jsonPath("$.length()").value(0));
        reprogramar(a, citaDeB, utc("17:00"), utc("17:45")).andExpect(status().isNotFound());
        cambiarEstado(a, citaDeB, "CANCELADA").andExpect(status().isNotFound());
        agendar(a, pacienteDeB, utc("16:00"), utc("16:45")).andExpect(status().isNotFound());

        listar(b, "desde=" + utc("00:00") + "&hasta=2030-01-08T00:00:00Z")
                .andExpect(jsonPath("$[0].estado").value("PROGRAMADA"));
    }

    @Test
    void laRestriccionDeLaBaseCubreLasPeticionesSimultaneas() throws Exception {
        Sesion sesion = api.registrar("Carrera");
        Long ana = api.crearPaciente(sesion, "Ana", "López");
        Long jorge = api.crearPaciente(sesion, "Jorge", "Santiago");
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        try {
            for (int ronda = 0; ronda < 5; ronda++) {
                String inicio = "2030-02-%02dT16:00:00Z".formatted(ronda + 1);
                String fin = "2030-02-%02dT16:45:00Z".formatted(ronda + 1);
                CountDownLatch salida = new CountDownLatch(1);
                List<Future<Integer>> resultados = new ArrayList<>();
                for (Long paciente : List.of(ana, jorge)) {
                    Callable<Integer> peticion = () -> {
                        salida.await();
                        return agendar(sesion, paciente, inicio, fin).andReturn().getResponse().getStatus();
                    };
                    resultados.add(hilos.submit(peticion));
                }
                salida.countDown();
                List<Integer> estados = new ArrayList<>();
                for (Future<Integer> resultado : resultados) {
                    estados.add(resultado.get());
                }
                assertThat(estados).containsExactlyInAnyOrder(201, 409);
            }
        } finally {
            hilos.shutdownNow();
        }
        Integer citas = jdbc.queryForObject(
                "SELECT count(*) FROM citas WHERE consultorio_id = ? AND estado <> 'CANCELADA'", Integer.class, sesion.consultorioId());
        assertThat(citas).isEqualTo(5);
    }
}
