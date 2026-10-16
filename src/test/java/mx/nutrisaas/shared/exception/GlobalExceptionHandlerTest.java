package mx.nutrisaas.shared.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@ExtendWith(OutputCaptureExtension.class)
@WebMvcTest(controllers = GlobalExceptionHandlerTest.ControladorDePrueba.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, GlobalExceptionHandlerTest.ControladorDePrueba.class})
class GlobalExceptionHandlerTest {

    private final MockMvc mockMvc;

    @Autowired
    GlobalExceptionHandlerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void deberiaResponder400ConDetalleDeCamposCuandoLaValidacionFalla() throws Exception {
        mockMvc.perform(post("/prueba/validacion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errores[0].campo").value("nombre"));
    }

    @Test
    void deberiaResponder404CuandoElRecursoNoExiste() throws Exception {
        mockMvc.perform(get("/prueba/no-encontrado"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Paciente no encontrado."));
    }

    @Test
    void deberiaResponder422CuandoSeViolaUnaReglaDeNegocio() throws Exception {
        mockMvc.perform(get("/prueba/regla"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("La cita se empalma con otra."));
    }

    @Test
    void deberiaResponder403CuandoSeDeniegaElAcceso() throws Exception {
        mockMvc.perform(get("/prueba/acceso-denegado"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Acceso denegado"));
    }

    @Test
    void deberiaResponder403CuandoSpringSecurityDeniegaElAcceso() throws Exception {
        mockMvc.perform(get("/prueba/acceso-denegado-spring")).andExpect(status().isForbidden());
    }

    @Test
    void deberiaResponder500SinFiltrarLaTrazaCuandoOcurreUnErrorInesperado() throws Exception {
        mockMvc.perform(get("/prueba/error"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("Ocurrió un error inesperado. Intenta de nuevo más tarde."))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("detalle-tecnico-secreto"))));
    }

    @Test
    void deberiaResponder409CuandoElValorEstaDuplicado() throws Exception {
        mockMvc.perform(get("/prueba/bd/23505"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El registro ya existe."))
                .andExpect(content().string(not(containsString("pacientes_email_key"))));
    }

    @Test
    void deberiaResponder409CuandoElHorarioSeEmpalma() throws Exception {
        mockMvc.perform(get("/prueba/bd/23P01"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El horario se empalma con otro registro."))
                .andExpect(content().string(not(containsString("citas_sin_empalme"))));
    }

    @Test
    void deberiaResponder409CuandoLaLlaveForaneaNoSeCumple() throws Exception {
        mockMvc.perform(get("/prueba/bd/23503"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La operación hace referencia a datos inexistentes o en uso."))
                .andExpect(content().string(not(containsString("citas_paciente_fk"))));
    }

    @Test
    void deberiaResponder400CuandoSeViolaUnaRestriccionCheck() throws Exception {
        mockMvc.perform(get("/prueba/bd/23514"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Algún dato no cumple las reglas de validación."))
                .andExpect(content().string(not(containsString("pacientes_sexo_check"))));
    }

    @Test
    void noDeberiaRegistrarEnElLogLosValoresDelRenglonQueViolaLaRestriccion(CapturedOutput salida) throws Exception {
        mockMvc.perform(get("/prueba/bd/23505")).andExpect(status().isConflict());

        assertThat(salida.getAll()).contains("SQLSTATE 23505").contains("citas_sin_empalme");
        assertThat(salida.getAll()).doesNotContain("valor-personal-secreto");
    }

    @Test
    void deberiaResponder409CuandoLaBaseCancelaPorDeadlockOFalloDeSerializacion() throws Exception {
        for (String sqlState : new String[] {"40P01", "40001"}) {
            mockMvc.perform(get("/prueba/bd/" + sqlState))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail")
                            .value("No se pudo completar la operación por un conflicto simultáneo; intenta de nuevo."));
        }
    }

    @Test
    void deberiaResponder409CuandoUnBloqueoCanceladoLlegaSinTraducirse() throws Exception {
        mockMvc.perform(get("/prueba/bloqueo"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("conflicto simultáneo")));
    }

    @Test
    void deberiaResponder500CuandoElSqlStateDeIntegridadNoEstaMapeado() throws Exception {
        mockMvc.perform(get("/prueba/bd/23502"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("Ocurrió un error inesperado. Intenta de nuevo más tarde."));
    }

    @RestController
    static class ControladorDePrueba {

        record SolicitudDePrueba(@NotBlank(message = "El nombre es obligatorio") String nombre) {}

        @PostMapping("/prueba/validacion")
        void validar(@Valid @RequestBody SolicitudDePrueba solicitud) {}

        @GetMapping("/prueba/no-encontrado")
        void noEncontrado() {
            throw new RecursoNoEncontradoException("Paciente no encontrado.");
        }

        @GetMapping("/prueba/regla")
        void regla() {
            throw new ReglaDeNegocioException("La cita se empalma con otra.");
        }

        @GetMapping("/prueba/acceso-denegado")
        void accesoDenegado() {
            throw new AccesoDenegadoException("sin permiso");
        }

        @GetMapping("/prueba/acceso-denegado-spring")
        void accesoDenegadoSpring() {
            throw new AccessDeniedException("sin permiso");
        }

        @GetMapping("/prueba/bd/{sqlState}")
        void integridad(@PathVariable String sqlState) {
            SQLException causa = new SQLException("duplicate key violates unique constraint \"citas_sin_empalme\"; Key (email)=(valor-personal-secreto)", sqlState);
            throw new DataIntegrityViolationException("no se pudo ejecutar", causa);
        }

        @GetMapping("/prueba/bloqueo")
        void bloqueo() {
            throw new org.springframework.dao.CannotAcquireLockException("deadlock");
        }

        @GetMapping("/prueba/error")
        void error() {
            throw new IllegalStateException("detalle-tecnico-secreto");
        }
    }
}
