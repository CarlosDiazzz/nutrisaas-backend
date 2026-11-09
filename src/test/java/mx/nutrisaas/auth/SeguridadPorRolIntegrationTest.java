package mx.nutrisaas.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import mx.nutrisaas.auth.security.JwtService;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.PruebaDeIntegracion;
import mx.nutrisaas.shared.tenant.UsuarioAutenticado;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** Los roles están separados en ambos sentidos: el PACIENTE no entra a las rutas del personal ni al revés. */
@PruebaDeIntegracion
class SeguridadPorRolIntegrationTest {

    /** Rutas públicas de autenticación: no exigen sesión, así que no se prueban por rol. */
    private static final Set<String> RUTAS_PUBLICAS = Set.of(
            "/api/auth/registro", "/api/auth/login", "/api/auth/refresh", "/api/auth/logout");
    private static final String PREFIJO_PUBLICO_MOVIL = "/api/auth/movil/";
    private static final String RUTA_LOGOUT_MOVIL = "/api/auth/movil/logout";
    private static final String PREFIJO_PACIENTE = "/api/paciente/";

    private final MockMvc mockMvc;
    private final ClienteApi api;
    private final JwtService jwtService;
    private final RequestMappingHandlerMapping mapeos;

    @Autowired
    SeguridadPorRolIntegrationTest(
            MockMvc mockMvc, ObjectMapper json, JwtService jwtService, RequestMappingHandlerMapping requestMappingHandlerMapping) {
        this.mockMvc = mockMvc;
        this.api = new ClienteApi(mockMvc, json);
        this.jwtService = jwtService;
        this.mapeos = requestMappingHandlerMapping;
    }

    private record Ruta(HttpMethod metodo, String ruta) {}

    private List<Ruta> rutasDeLaApi() {
        List<Ruta> rutas = new ArrayList<>();
        for (var entrada : mapeos.getHandlerMethods().entrySet()) {
            RequestMappingInfo info = entrada.getKey();
            HandlerMethod manejador = entrada.getValue();
            if (!manejador.getBeanType().isAnnotationPresent(RestController.class)
                    || !manejador.getBeanType().getPackageName().startsWith("mx.nutrisaas")) {
                continue;
            }
            Set<String> patrones = info.getPathPatternsCondition().getPatternValues();
            Set<org.springframework.web.bind.annotation.RequestMethod> metodos = info.getMethodsCondition().getMethods();
            for (String patron : patrones) {
                String ruta = patron.replaceAll("\\{[^}]+}", "1");
                if (metodos.isEmpty()) {
                    rutas.add(new Ruta(HttpMethod.GET, ruta));
                }
                metodos.forEach(m -> rutas.add(new Ruta(HttpMethod.valueOf(m.name()), ruta)));
            }
        }
        return rutas;
    }

    private String tokenDePaciente() {
        return jwtService.generar(new UsuarioAutenticado(9_001L, "PACIENTE", 1L, "Ana", 9_002L));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder peticion(Ruta ruta, String token) {
        return request(ruta.metodo(), ruta.ruta())
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}");
    }

    @Test
    void unPacienteDeberiaRecibir403EnTodasLasRutasDelPersonal() throws Exception {
        String token = tokenDePaciente();
        List<Ruta> delPersonal = rutasDeLaApi().stream()
                .filter(r -> !RUTAS_PUBLICAS.contains(r.ruta()))
                .filter(r -> !r.ruta().startsWith(PREFIJO_PUBLICO_MOVIL) && !r.ruta().startsWith(PREFIJO_PACIENTE))
                .toList();

        assertThat(delPersonal.size()).as("rutas del personal encontradas").isGreaterThanOrEqualTo(50);
        for (Ruta ruta : delPersonal) {
            mockMvc.perform(peticion(ruta, token))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void unNutriologoDeberiaRecibir403EnTodasLasRutasDelPaciente() throws Exception {
        Sesion nutriologo = api.registrar("Seguridad por rol");
        List<Ruta> delPaciente = new ArrayList<>(rutasDeLaApi().stream()
                .filter(r -> r.ruta().startsWith(PREFIJO_PACIENTE) || r.ruta().equals(RUTA_LOGOUT_MOVIL))
                .toList());
        // La regla protege el prefijo completo: también las rutas del paciente que lleguen en secciones futuras.
        delPaciente.add(new Ruta(HttpMethod.GET, "/api/paciente/ruta-futura"));

        for (Ruta ruta : delPaciente) {
            mockMvc.perform(peticion(ruta, nutriologo.tokenAcceso()))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void lasRutasDelPacienteSinSesionDeberianResponder401() throws Exception {
        mockMvc.perform(get("/api/paciente/yo")).andExpect(status().isUnauthorized());
    }
}
