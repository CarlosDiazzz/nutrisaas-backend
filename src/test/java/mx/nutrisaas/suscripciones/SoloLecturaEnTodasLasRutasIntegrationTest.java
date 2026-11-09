package mx.nutrisaas.suscripciones;

import static mx.nutrisaas.support.EscenarioSuscripcion.pagado;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.EscenarioSuscripcion;
import mx.nutrisaas.support.PruebaDeIntegracion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Recorre <b>todas</b> las rutas registradas del nutriólogo con el consultorio vencido (solo lectura): ningún
 * {@code POST}, {@code PUT}, {@code PATCH} ni {@code DELETE} pasa, salvo las excepciones, y todos los {@code GET}
 * responden igual que con la suscripción al corriente.
 */
@PruebaDeIntegracion
class SoloLecturaEnTodasLasRutasIntegrationTest {

    private static final Set<HttpMethod> ESCRITURA = Set.of(HttpMethod.POST, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE);
    private static final String PREFIJO_AUTH = "/api/auth/";
    private static final String PREFIJO_PACIENTE = "/api/paciente/";
    private static final String PREFIJO_ADMIN = "/api/admin/";
    private static final String PREFIJO_SUSCRIPCION = "/api/suscripcion";

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;
    private final EscenarioSuscripcion escenario;
    private final RequestMappingHandlerMapping mapeos;

    @Autowired
    SoloLecturaEnTodasLasRutasIntegrationTest(
            MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc, RequestMappingHandlerMapping requestMappingHandlerMapping) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
        this.escenario = new EscenarioSuscripcion(api, jdbc);
        this.mapeos = requestMappingHandlerMapping;
    }

    private record Ruta(HttpMethod metodo, String ruta) {
        @Override
        public String toString() {
            return metodo + " " + ruta;
        }
    }

    /** Rutas del nutriólogo: todo lo que no es de autenticación, de la app del paciente ni del administrador. */
    private List<Ruta> rutasDelNutriologo() {
        List<Ruta> rutas = new ArrayList<>();
        for (var entrada : mapeos.getHandlerMethods().entrySet()) {
            RequestMappingInfo info = entrada.getKey();
            HandlerMethod manejador = entrada.getValue();
            if (!manejador.getBeanType().isAnnotationPresent(RestController.class)
                    || !manejador.getBeanType().getPackageName().startsWith("mx.nutrisaas")) {
                continue;
            }
            var metodos = info.getMethodsCondition().getMethods();
            for (String patron : info.getPathPatternsCondition().getPatternValues()) {
                String ruta = patron.replaceAll("\\{[^}]+}", "1");
                if (ruta.startsWith(PREFIJO_AUTH) || ruta.startsWith(PREFIJO_PACIENTE) || ruta.startsWith(PREFIJO_ADMIN)) {
                    continue;
                }
                if (metodos.isEmpty()) {
                    rutas.add(new Ruta(HttpMethod.GET, ruta));
                }
                metodos.forEach(m -> rutas.add(new Ruta(HttpMethod.valueOf(m.name()), ruta)));
            }
        }
        return rutas;
    }

    private MvcResult llamar(Ruta ruta, Sesion sesion) throws Exception {
        MockHttpServletRequestBuilder peticion = request(ruta.metodo(), ruta.ruta())
                .header("Authorization", "Bearer " + sesion.tokenAcceso())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}");
        return mockMvc.perform(peticion).andReturn();
    }

    private static String codigoDelProblema(MvcResult resultado) {
        try {
            String cuerpo = resultado.getResponse().getContentAsString();
            return cuerpo.isBlank() ? null : JsonPath.read(cuerpo, "$.codigo");
        } catch (Exception ex) {
            return null;
        }
    }

    @Test
    void conLaSuscripcionVencidaNingunaEscrituraDelNutriologoDeberiaPasarYLosGetDeberianResponderIgual() throws Exception {
        Sesion alCorriente = api.registrar("Barrido al corriente");
        Sesion vencida = escenario.consultorio("Barrido vencida", pagado("Profesional", "10-01", "11-01"));
        List<Ruta> rutas = rutasDelNutriologo();
        List<Ruta> escrituras = rutas.stream().filter(r -> ESCRITURA.contains(r.metodo())).toList();
        List<Ruta> lecturas = rutas.stream().filter(r -> r.metodo() == HttpMethod.GET).toList();
        assertThat(escrituras.size()).as("rutas de escritura encontradas").isGreaterThanOrEqualTo(25);
        assertThat(lecturas.size()).as("rutas de lectura encontradas").isGreaterThanOrEqualTo(25);

        // Lectura: mismo código con la suscripción al corriente y con la vencida.
        Map<Ruta, Integer> diferencias = new LinkedHashMap<>();
        for (Ruta ruta : lecturas) {
            int antes = llamar(ruta, alCorriente).getResponse().getStatus();
            MvcResult despues = llamar(ruta, vencida);
            if (antes != despues.getResponse().getStatus() || "SUSCRIPCION_VENCIDA".equals(codigoDelProblema(despues))) {
                diferencias.put(ruta, despues.getResponse().getStatus());
            }
        }
        assertThat(diferencias).as("GET que cambian con la suscripción vencida").isEmpty();

        // Escritura: 403 SUSCRIPCION_VENCIDA en todas, salvo la suscripción misma.
        List<Ruta> rechazadas = new ArrayList<>();
        List<Ruta> exentas = new ArrayList<>();
        for (Ruta ruta : escrituras) {
            MvcResult resultado = llamar(ruta, vencida);
            boolean bloqueada = resultado.getResponse().getStatus() == 403
                    && "SUSCRIPCION_VENCIDA".equals(codigoDelProblema(resultado));
            if (ruta.ruta().startsWith(PREFIJO_SUSCRIPCION)) {
                exentas.add(ruta);
                assertThat(bloqueada).as("%s debe seguir permitido", ruta).isFalse();
            } else if (bloqueada) {
                rechazadas.add(ruta);
            } else {
                assertThat(bloqueada).as("%s debería rechazarse con SUSCRIPCION_VENCIDA (respondió %d)", ruta, resultado.getResponse().getStatus()).isTrue();
            }
        }
        assertThat(rechazadas).hasSize(escrituras.size() - exentas.size());
        assertThat(exentas).extracting(Ruta::ruta).containsExactly("/api/suscripcion/solicitudes");
    }

    @Test
    void unaRutaFuturaDeEscrituraTambienDeberiaQuedarProtegida() throws Exception {
        Sesion vencida = escenario.consultorio("Barrido ruta futura", pagado("Profesional", "10-01", "11-01"));

        MvcResult resultado = llamar(new Ruta(HttpMethod.POST, "/api/ruta-futura"), vencida);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(403);
        assertThat(codigoDelProblema(resultado)).isEqualTo("SUSCRIPCION_VENCIDA");
    }

    @Test
    void conLaSuscripcionAlCorrienteLaEscrituraNoDeberiaQuedarBloqueadaPorElFiltro() throws Exception {
        Sesion alCorriente = api.registrar("Barrido sin bloqueo");

        List<Ruta> bloqueadas = new ArrayList<>();
        for (Ruta ruta : rutasDelNutriologo().stream().filter(r -> ESCRITURA.contains(r.metodo())).toList()) {
            if ("SUSCRIPCION_VENCIDA".equals(codigoDelProblema(llamar(ruta, alCorriente)))) {
                bloqueadas.add(ruta);
            }
        }

        assertThat(bloqueadas).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM suscripciones WHERE consultorio_id = ?", Integer.class, alCorriente.consultorioId()))
                .isEqualTo(1);
    }
}
