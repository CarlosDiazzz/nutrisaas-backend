package mx.nutrisaas.nutriologo;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.PruebaDeIntegracion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@PruebaDeIntegracion
class NutriologoIntegrationTest {

    private final MockMvc mockMvc;
    private final ClienteApi api;

    @Autowired
    NutriologoIntegrationTest(MockMvc mockMvc, ObjectMapper json) {
        this.mockMvc = mockMvc;
        this.api = new ClienteApi(mockMvc, json);
    }

    @Test
    void deberiaActualizarElPerfilProfesionalDelUsuario() throws Exception {
        Sesion sesion = api.registrar("Perfil");

        mockMvc.perform(ClienteApi.conSesion(put("/api/nutriologos/yo"), sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of(
                                "nombre", "Laura María",
                                "primerApellido", "Méndez",
                                "segundoApellido", "Ruiz",
                                "cedulaProfesional", String.valueOf(10_000_000 + (System.nanoTime() % 80_000_000)),
                                "especialidad", "Nutrición clínica"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Laura María"))
                .andExpect(jsonPath("$.especialidad").value("Nutrición clínica"))
                .andExpect(jsonPath("$.esResponsable").value(true));

        mockMvc.perform(ClienteApi.conSesion(get("/api/nutriologos/yo"), sesion))
                .andExpect(jsonPath("$.segundoApellido").value("Ruiz"))
                .andExpect(jsonPath("$.email").value(sesion.correo()));
    }

    @Test
    void deberiaResponder409CuandoLaCedulaYaPerteneceAOtroNutriologo() throws Exception {
        Sesion primero = api.registrar("Cedula 1");
        Sesion segundo = api.registrar("Cedula 2");
        String cedula = String.valueOf(10_000_000 + (System.nanoTime() % 80_000_000));
        Map<String, Object> perfil = Map.of("nombre", "Laura", "primerApellido", "Méndez", "cedulaProfesional", cedula);

        mockMvc.perform(ClienteApi.conSesion(put("/api/nutriologos/yo"), primero)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(perfil)))
                .andExpect(status().isOk());

        mockMvc.perform(ClienteApi.conSesion(put("/api/nutriologos/yo"), segundo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(perfil)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El registro ya existe."));
    }

    @Test
    void deberiaResponder400CuandoLaCedulaNoTieneEntre7Y8Digitos() throws Exception {
        Sesion sesion = api.registrar("Cedula invalida");

        mockMvc.perform(ClienteApi.conSesion(put("/api/nutriologos/yo"), sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of("nombre", "Laura", "primerApellido", "Méndez", "cedulaProfesional", "12"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deberiaListarSoloLosNutriologosDelPropioConsultorio() throws Exception {
        Sesion a = api.registrar("Lista A");
        api.registrar("Lista B");

        mockMvc.perform(ClienteApi.conSesion(get("/api/nutriologos"), a))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(a.usuarioId()))
                .andExpect(jsonPath("$[0].nombreCompleto").value("Laura Méndez"));
    }
}
