package mx.nutrisaas.progreso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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

/** Con «hoy» = lunes 15/03/2027 (reloj fijo). */
@PruebaDeIntegracion
@Import(RelojFijoConfig.class)
class RegistroPesoIntegrationTest {

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;
    private final ClientePaciente cliente;

    @Autowired
    RegistroPesoIntegrationTest(MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc, EnviadorCorreoDePrueba correo) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
        this.cliente = new ClientePaciente(mockMvc, json, correo);
    }

    private record Contexto(Sesion nutriologo, Long pacienteId, SesionPaciente paciente) {}

    private Contexto nuevaAna(String consultorio) throws Exception {
        Sesion nutriologo = api.registrar(consultorio);
        Long ana = api.crearPaciente(nutriologo, "Ana", "López", "1995-04-10");
        return new Contexto(nutriologo, ana, cliente.activar(nutriologo, ana));
    }

    private ResultActions guardar(SesionPaciente sesion, String fecha, Map<String, Object> cuerpo) throws Exception {
        return mockMvc.perform(ClientePaciente.conSesion(put("/api/paciente/registros/" + fecha), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(cuerpo)));
    }

    private static Map<String, Object> peso(double kg) {
        return Map.of("pesoKg", kg);
    }

    private int registrosDe(Long pacienteId) {
        return jdbc.queryForObject("SELECT count(*) FROM registros_progreso WHERE paciente_id = ?", Integer.class, pacienteId);
    }

    @Test
    void deberiaCrearElRegistroDelDiaConPesoCinturaYNotas() throws Exception {
        Contexto ana = nuevaAna("Registro crear");
        Map<String, Object> cuerpo = new HashMap<>();
        cuerpo.put("pesoKg", 67.3);
        cuerpo.put("cinturaCm", 78.0);
        cuerpo.put("notas", "  Después de caminar  ");

        guardar(ana.paciente(), "2027-03-15", cuerpo)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fecha").value("2027-03-15"))
                .andExpect(jsonPath("$.pesoKg").value(67.3))
                .andExpect(jsonPath("$.cinturaCm").value(78.0))
                .andExpect(jsonPath("$.notas").value("Después de caminar"));

        assertThat(registrosDe(ana.pacienteId())).isEqualTo(1);
    }

    @Test
    void actualizarElMismoDiaNoDeberiaCrearOtroRegistro() throws Exception {
        Contexto ana = nuevaAna("Registro actualizar");
        Map<String, Object> primero = new HashMap<>();
        primero.put("pesoKg", 67.3);
        primero.put("cinturaCm", 78.0);
        primero.put("notas", "Mañana");
        guardar(ana.paciente(), "2027-03-15", primero).andExpect(status().isOk());

        guardar(ana.paciente(), "2027-03-15", peso(67.0))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pesoKg").value(67.0))
                // Es un reemplazo del registro: lo que no se envía se borra.
                .andExpect(jsonPath("$.cinturaCm").doesNotExist())
                .andExpect(jsonPath("$.notas").doesNotExist());

        assertThat(registrosDe(ana.pacienteId())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT peso_kg FROM registros_progreso WHERE paciente_id = ?", java.math.BigDecimal.class, ana.pacienteId()))
                .isEqualByComparingTo("67.00");
    }

    @Test
    void dosPeticionesSimultaneasDelMismoDiaDeberianTerminarEnUnSoloRegistro() throws Exception {
        Contexto ana = nuevaAna("Registro simultáneo");
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        CountDownLatch salida = new CountDownLatch(1);
        List<Future<Integer>> resultados = new ArrayList<>();
        for (double kg : new double[] {67.1, 67.2}) {
            resultados.add(hilos.submit(() -> {
                salida.await();
                return guardar(ana.paciente(), "2027-03-14", peso(kg)).andReturn().getResponse().getStatus();
            }));
        }
        salida.countDown();

        for (Future<Integer> resultado : resultados) {
            assertThat(resultado.get()).isEqualTo(200);
        }
        hilos.shutdown();
        assertThat(registrosDe(ana.pacienteId())).isEqualTo(1);
    }

    @Test
    void unaFechaFuturaDeberiaResponder400() throws Exception {
        Contexto ana = nuevaAna("Registro futuro");

        guardar(ana.paciente(), "2027-03-16", peso(67.3))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("No puedes registrar una fecha futura."));
        assertThat(registrosDe(ana.pacienteId())).isZero();
    }

    @Test
    void laVentanaDeberiaSerDe90DiasHaciaAtras() throws Exception {
        Contexto ana = nuevaAna("Registro ventana");

        // Hoy 15/03/2027 − 90 días = 15/12/2026: el último día permitido.
        guardar(ana.paciente(), "2026-12-15", peso(72.4)).andExpect(status().isOk());
        guardar(ana.paciente(), "2026-12-14", peso(72.4))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Solo puedes registrar los últimos 90 días."));
    }

    @Test
    void elHoyDelConsultorioDeberiaMandarSobreElDeLaZonaDelServidor() throws Exception {
        Contexto ana = nuevaAna("Registro zona");
        jdbc.update("UPDATE consultorios SET zona_horaria = 'Asia/Tokyo' WHERE id = ?", ana.nutriologo().consultorioId());

        // 16:00 UTC del lunes 15 ya es el martes 16 en Tokio: el 16 es «hoy» y el 17 sigue siendo futuro.
        guardar(ana.paciente(), "2027-03-16", peso(67.3)).andExpect(status().isOk());
        guardar(ana.paciente(), "2027-03-17", peso(67.3)).andExpect(status().isBadRequest());
    }

    @Test
    void elPesoYLasMedidasDeberianValidarseComoLaTabla() throws Exception {
        Contexto ana = nuevaAna("Registro validación");

        guardar(ana.paciente(), "2027-03-15", Map.of()).andExpect(status().isBadRequest());
        guardar(ana.paciente(), "2027-03-15", peso(0)).andExpect(status().isBadRequest());
        guardar(ana.paciente(), "2027-03-15", peso(-5)).andExpect(status().isBadRequest());
        guardar(ana.paciente(), "2027-03-15", peso(500)).andExpect(status().isBadRequest());
        guardar(ana.paciente(), "2027-03-15", Map.of("pesoKg", 67.3, "cinturaCm", 0)).andExpect(status().isBadRequest());
        guardar(ana.paciente(), "2027-03-15", Map.of("pesoKg", 67.3, "cinturaCm", 301)).andExpect(status().isBadRequest());
        guardar(ana.paciente(), "2027-03-15", Map.of("pesoKg", 67.3, "notas", "x".repeat(256))).andExpect(status().isBadRequest());
        guardar(ana.paciente(), "no-es-fecha", peso(67.3)).andExpect(status().isBadRequest());

        guardar(ana.paciente(), "2027-03-15", Map.of("pesoKg", 499.99, "notas", "x".repeat(255))).andExpect(status().isOk());
        assertThat(registrosDe(ana.pacienteId())).isEqualTo(1);
    }

    @Test
    void borrarDeberiaQuitarSoloElRegistroPropioDeEseDia() throws Exception {
        Contexto ana = nuevaAna("Registro borrar");
        guardar(ana.paciente(), "2027-03-15", peso(67.3)).andExpect(status().isOk());
        guardar(ana.paciente(), "2027-03-14", peso(67.8)).andExpect(status().isOk());

        mockMvc.perform(ClientePaciente.conSesion(delete("/api/paciente/registros/2027-03-15"), ana.paciente()))
                .andExpect(status().isNoContent());

        assertThat(registrosDe(ana.pacienteId())).isEqualTo(1);
        mockMvc.perform(ClientePaciente.conSesion(delete("/api/paciente/registros/2027-03-15"), ana.paciente()))
                .andExpect(status().isNotFound());
    }

    @Test
    void unPacienteNoDeberiaTocarLosRegistrosDeOtro() throws Exception {
        Contexto ana = nuevaAna("Registro aislamiento");
        Long jorge = api.crearPaciente(ana.nutriologo(), "Jorge", "Santiago", "1990-05-20");
        SesionPaciente deJorge = cliente.activar(ana.nutriologo(), jorge);
        guardar(ana.paciente(), "2027-03-15", peso(67.3)).andExpect(status().isOk());

        // Jorge usa la misma fecha: crea el suyo sin tocar el de Ana, y no puede borrar el de ella.
        guardar(deJorge, "2027-03-15", peso(80.0)).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT peso_kg FROM registros_progreso WHERE paciente_id = ?", java.math.BigDecimal.class, ana.pacienteId()))
                .isEqualByComparingTo("67.30");
        mockMvc.perform(ClientePaciente.conSesion(delete("/api/paciente/registros/2027-03-15"), deJorge)).andExpect(status().isNoContent());
        assertThat(registrosDe(ana.pacienteId())).isEqualTo(1);
        mockMvc.perform(ClientePaciente.conSesion(delete("/api/paciente/registros/2027-03-15"), deJorge)).andExpect(status().isNotFound());
    }

    @Test
    void elNutriologoYLaFaltaDeSesionNoDeberianEntrar() throws Exception {
        Contexto ana = nuevaAna("Registro seguridad");

        mockMvc.perform(ClienteApi.conSesion(put("/api/paciente/registros/2027-03-15"), ana.nutriologo())
                        .contentType(MediaType.APPLICATION_JSON).content(api.aJson(peso(67.3))))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/paciente/registros/2027-03-15").contentType(MediaType.APPLICATION_JSON).content(api.aJson(peso(67.3))))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(ClienteApi.conSesion(delete("/api/paciente/registros/2027-03-15"), ana.nutriologo())).andExpect(status().isForbidden());
    }

    @Test
    void unPacienteDadoDeBajaNoDeberiaRegistrar() throws Exception {
        Contexto ana = nuevaAna("Registro baja");
        mockMvc.perform(ClienteApi.conSesion(delete("/api/pacientes/" + ana.pacienteId()), ana.nutriologo())).andExpect(status().isNoContent());

        guardar(ana.paciente(), "2027-03-15", peso(67.3)).andExpect(status().isForbidden());
        assertThat(registrosDe(ana.pacienteId())).isZero();
    }
}
