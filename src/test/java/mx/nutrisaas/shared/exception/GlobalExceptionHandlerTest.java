package mx.nutrisaas.shared.exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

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

        @GetMapping("/prueba/error")
        void error() {
            throw new IllegalStateException("detalle-tecnico-secreto");
        }
    }
}
