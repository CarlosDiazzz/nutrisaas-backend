package mx.nutrisaas.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import mx.nutrisaas.admin.service.AdministradorService;
import mx.nutrisaas.auth.security.JwtService;
import mx.nutrisaas.shared.tenant.UsuarioAutenticado;
import mx.nutrisaas.support.ClienteAdmin;
import mx.nutrisaas.support.ClienteAdmin.SesionAdmin;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.PruebaDeIntegracion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Los tres roles quedan separados en todas las direcciones. Recorre <b>todas</b> las rutas registradas y comprueba, con un
 * token de cada rol y sin token:
 *
 * <pre>
 * Token       Rutas del nutriólogo   Rutas del paciente   /api/admin/**
 * ADMIN       403                    403                  permitidas
 * NUTRIOLOGO  permitidas             403                  403
 * PACIENTE    403                    permitidas           403
 * Sin token   401                    401                  401
 * </pre>
 */
@PruebaDeIntegracion
class SeguridadDeLosTresRolesIntegrationTest {

    /** Rutas públicas de autenticación: no exigen sesión, así que no se prueban por rol. */
    private static final Set<String> RUTAS_PUBLICAS = Set.of(
            "/api/auth/registro", "/api/auth/login", "/api/auth/refresh", "/api/auth/logout");
    private static final String PREFIJO_AUTH_MOVIL = "/api/auth/movil/";
    private static final String RUTA_LOGOUT_MOVIL = "/api/auth/movil/logout";
    private static final String RUTA_YO = "/api/auth/yo";
    private static final String PREFIJO_PACIENTE = "/api/paciente/";
    private static final String PREFIJO_ADMIN = "/api/admin/";
    /** Un id que no existe: ninguna ruta con efectos secundarios toca datos reales. */
    private static final String ID_INEXISTENTE = "2147483647";

    private final MockMvc mockMvc;
    private final ClienteApi api;
    private final ClienteAdmin clienteAdmin;
    private final JwtService jwtService;
    private final RequestMappingHandlerMapping mapeos;

    @Autowired
    SeguridadDeLosTresRolesIntegrationTest(
            MockMvc mockMvc,
            ObjectMapper json,
            AdministradorService administradores,
            JwtService jwtService,
            RequestMappingHandlerMapping requestMappingHandlerMapping) {
        this.mockMvc = mockMvc;
        this.api = new ClienteApi(mockMvc, json);
        this.clienteAdmin = new ClienteAdmin(mockMvc, json, administradores);
        this.jwtService = jwtService;
        this.mapeos = requestMappingHandlerMapping;
    }

    private record Ruta(HttpMethod metodo, String ruta) {
        @Override
        public String toString() {
            return metodo + " " + ruta;
        }
    }

    private record Rutas(List<Ruta> delNutriologo, List<Ruta> delPaciente, List<Ruta> delAdministrador) {}

    private Rutas rutasDeLaApi() {
        List<Ruta> nutriologo = new ArrayList<>();
        List<Ruta> paciente = new ArrayList<>();
        List<Ruta> administrador = new ArrayList<>();
        for (var entrada : mapeos.getHandlerMethods().entrySet()) {
            RequestMappingInfo info = entrada.getKey();
            HandlerMethod manejador = entrada.getValue();
            if (!manejador.getBeanType().isAnnotationPresent(RestController.class)
                    || !manejador.getBeanType().getPackageName().startsWith("mx.nutrisaas")) {
                continue;
            }
            var metodos = info.getMethodsCondition().getMethods();
            for (String patron : info.getPathPatternsCondition().getPatternValues()) {
                String ruta = patron.replaceAll("\\{[^}]+}", ID_INEXISTENTE);
                List<Ruta> destino;
                if (RUTAS_PUBLICAS.contains(ruta) || ruta.equals(RUTA_YO)) {
                    continue; // las públicas no llevan rol; /yo lo comparten el nutriólogo y el administrador
                } else if (ruta.startsWith(PREFIJO_ADMIN)) {
                    destino = administrador;
                } else if (ruta.startsWith(PREFIJO_PACIENTE) || ruta.equals(RUTA_LOGOUT_MOVIL)) {
                    destino = paciente;
                } else if (ruta.startsWith(PREFIJO_AUTH_MOVIL)) {
                    continue; // login, activar y refresh móviles son públicos
                } else {
                    destino = nutriologo;
                }
                final List<Ruta> lista = destino;
                if (metodos.isEmpty()) {
                    lista.add(new Ruta(HttpMethod.GET, ruta));
                }
                metodos.forEach(m -> lista.add(new Ruta(HttpMethod.valueOf(m.name()), ruta)));
            }
        }
        return new Rutas(nutriologo, paciente, administrador);
    }

    private MockHttpServletRequestBuilder peticion(Ruta ruta, String token) {
        MockHttpServletRequestBuilder peticion =
                request(ruta.metodo(), ruta.ruta()).contentType(MediaType.APPLICATION_JSON).content("{}");
        return token == null ? peticion : peticion.header("Authorization", "Bearer " + token);
    }

    private int estado(Ruta ruta, String token) throws Exception {
        return mockMvc.perform(peticion(ruta, token)).andReturn().getResponse().getStatus();
    }

    private void todasDeberianResponder(List<Ruta> rutas, String token, int esperado, String quien) throws Exception {
        for (Ruta ruta : rutas) {
            assertThat(estado(ruta, token)).as("%s en %s", quien, ruta).isEqualTo(esperado);
        }
    }

    /** «Permitida»: pasa la seguridad por rol (puede responder 400, 404…, pero no 401 ni 403 por el rol). */
    private void todasDeberianPasarLaSeguridad(List<Ruta> rutas, String token, String quien) throws Exception {
        for (Ruta ruta : rutas) {
            int estado = estado(ruta, token);
            assertThat(estado).as("%s en %s", quien, ruta).isNotEqualTo(401);
            assertThat(estado).as("%s en %s", quien, ruta).isNotEqualTo(403);
        }
    }

    @Test
    void deberiaEncontrarLasRutasDeLosTresRolesParaQueLaMatrizNoQuedeVacia() {
        Rutas rutas = rutasDeLaApi();

        assertThat(rutas.delNutriologo().size()).as("rutas del nutriólogo").isGreaterThanOrEqualTo(50);
        assertThat(rutas.delPaciente().size()).as("rutas del paciente").isGreaterThanOrEqualTo(10);
        assertThat(rutas.delAdministrador().size()).as("rutas del administrador").isGreaterThanOrEqualTo(13);
    }

    @Test
    void elAdministradorDeberiaRecibir403EnLasRutasDelNutriologoYDelPacienteYPasarLasSuyas() throws Exception {
        SesionAdmin admin = clienteAdmin.crearYEntrar();
        Rutas rutas = rutasDeLaApi();

        todasDeberianResponder(rutas.delNutriologo(), admin.tokenAcceso(), 403, "ADMIN");
        todasDeberianResponder(rutas.delPaciente(), admin.tokenAcceso(), 403, "ADMIN");
        todasDeberianPasarLaSeguridad(rutas.delAdministrador(), admin.tokenAcceso(), "ADMIN");
    }

    @Test
    void elNutriologoDeberiaPasarSusRutasYRecibir403EnLasDelPacienteYDelAdministrador() throws Exception {
        Sesion nutriologo = api.registrar("Matriz de roles");
        Rutas rutas = rutasDeLaApi();

        todasDeberianPasarLaSeguridad(rutas.delNutriologo(), nutriologo.tokenAcceso(), "NUTRIOLOGO");
        todasDeberianResponder(rutas.delPaciente(), nutriologo.tokenAcceso(), 403, "NUTRIOLOGO");
        todasDeberianResponder(rutas.delAdministrador(), nutriologo.tokenAcceso(), 403, "NUTRIOLOGO");
    }

    @Test
    void elPacienteDeberiaPasarSusRutasYRecibir403EnLasDelNutriologoYDelAdministrador() throws Exception {
        String token = jwtService.generar(new UsuarioAutenticado(9_101L, "PACIENTE", 1L, "Ana", 9_102L));
        Rutas rutas = rutasDeLaApi();

        todasDeberianResponder(rutas.delNutriologo(), token, 403, "PACIENTE");
        todasDeberianPasarLaSeguridad(rutas.delPaciente(), token, "PACIENTE");
        todasDeberianResponder(rutas.delAdministrador(), token, 403, "PACIENTE");
    }

    @Test
    void sinTokenTodasLasRutasProtegidasDeberianResponder401() throws Exception {
        Rutas rutas = rutasDeLaApi();

        todasDeberianResponder(rutas.delNutriologo(), null, 401, "sin token");
        todasDeberianResponder(rutas.delPaciente(), null, 401, "sin token");
        todasDeberianResponder(rutas.delAdministrador(), null, 401, "sin token");
    }

    @Test
    void unTokenInvalidoOVencidoDeberiaResponder401IgualQueSinToken() throws Exception {
        Rutas rutas = rutasDeLaApi();

        todasDeberianResponder(rutas.delAdministrador(), "esto.no.es-un-jwt", 401, "token inválido");
    }

    @Test
    void unaRutaFuturaBajoApiAdminDeberiaQuedarProtegidaPorElPrefijo() throws Exception {
        SesionAdmin admin = clienteAdmin.crearYEntrar();
        Sesion nutriologo = api.registrar("Ruta futura de admin");
        Ruta futura = new Ruta(HttpMethod.GET, "/api/admin/ruta-futura");

        assertThat(estado(futura, null)).isEqualTo(401);
        assertThat(estado(futura, nutriologo.tokenAcceso())).isEqualTo(403);
        assertThat(estado(futura, admin.tokenAcceso())).as("el administrador pasa la seguridad; la ruta no existe").isEqualTo(404);
    }

    @Test
    void unaRutaFuturaDelNutriologoNoDeberiaAbrirseAlAdministrador() throws Exception {
        SesionAdmin admin = clienteAdmin.crearYEntrar();

        assertThat(estado(new Ruta(HttpMethod.GET, "/api/ruta-futura-del-consultorio"), admin.tokenAcceso())).isEqualTo(403);
    }
}
