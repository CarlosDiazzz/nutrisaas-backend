package mx.nutrisaas.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.ClientePaciente;
import mx.nutrisaas.support.ClientePaciente.SesionPaciente;
import mx.nutrisaas.support.EnviadorCorreoDePrueba;
import mx.nutrisaas.support.PruebaDeIntegracion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Regresión de la prueba de carga (HU-31): varios inicios de sesión SIMULTÁNEOS de la misma cuenta (varios
 * dispositivos, o un cliente que reintenta) provocaban un deadlock en {@code usuarios} y respuestas 500/409 tras 30 s.
 */
@PruebaDeIntegracion
class LoginConcurrenteIntegrationTest {

    private static final int SESIONES_SIMULTANEAS = 12;
    private static final int SEGUNDOS_MAXIMOS = 25;

    private final MockMvc mockMvc;
    private final ObjectMapper json;
    private final ClienteApi api;
    private final ClientePaciente clientePaciente;

    @Autowired
    LoginConcurrenteIntegrationTest(MockMvc mockMvc, ObjectMapper json, EnviadorCorreoDePrueba correo) {
        this.mockMvc = mockMvc;
        this.json = json;
        this.api = new ClienteApi(mockMvc, json);
        this.clientePaciente = new ClientePaciente(mockMvc, json, correo);
    }

    @Test
    void deberiaAtenderLoginsSimultaneosDeLaMismaCuentaDelPersonal() throws Exception {
        Sesion nutriologo = api.registrar("Consultorio concurrente");

        List<Integer> estados = lanzarEnParalelo(() -> estadoDeLogin("/api/auth/login", nutriologo.correo(), ClienteApi.CONTRASENA));

        assertThat(estados).hasSize(SESIONES_SIMULTANEAS).containsOnly(200);
    }

    @Test
    void deberiaAtenderLoginsSimultaneosDeLaMismaCuentaMovil() throws Exception {
        Sesion nutriologo = api.registrar("Consultorio concurrente móvil");
        Long pacienteId = api.crearPaciente(nutriologo, "Ana", "López");
        SesionPaciente paciente = clientePaciente.activar(nutriologo, pacienteId);

        List<Integer> estados = lanzarEnParalelo(() -> estadoDeLogin("/api/auth/movil/login", paciente.correo(), ClientePaciente.CONTRASENA));

        assertThat(estados).hasSize(SESIONES_SIMULTANEAS).containsOnly(200);
    }

    private int estadoDeLogin(String ruta, String correo, String contrasena) throws Exception {
        return mockMvc.perform(post(ruta)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", correo, "password", contrasena))))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    /** Lanza todas las tareas a la vez (compuerta común) y devuelve los estados HTTP; falla si tardan demasiado. */
    private List<Integer> lanzarEnParalelo(Callable<Integer> tarea) throws Exception {
        ExecutorService hilos = Executors.newFixedThreadPool(SESIONES_SIMULTANEAS);
        try {
            CountDownLatch salida = new CountDownLatch(1);
            List<Future<Integer>> futuros = new ArrayList<>();
            for (int i = 0; i < SESIONES_SIMULTANEAS; i++) {
                futuros.add(hilos.submit(() -> {
                    salida.await();
                    return tarea.call();
                }));
            }
            salida.countDown();
            List<Integer> estados = new ArrayList<>();
            for (Future<Integer> futuro : futuros) {
                estados.add(futuro.get(SEGUNDOS_MAXIMOS, TimeUnit.SECONDS));
            }
            return estados;
        } finally {
            hilos.shutdownNow();
        }
    }
}
