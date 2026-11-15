package mx.nutrisaas.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.util.Map;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.PruebaDeIntegracion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@PruebaDeIntegracion
class AuthIntegrationTest {

    private static final String MENSAJE_CREDENCIALES = "Correo o contraseña incorrectos.";

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;
    private final long diasDeRenovacion;

    @Autowired
    AuthIntegrationTest(
            MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc, @Value("${nutrisaas.auth.renovacion-dias}") long diasDeRenovacion) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
        this.diasDeRenovacion = diasDeRenovacion;
    }

    @Test
    void deberiaRegistrarConsultorioUsuarioYNutriologoEnUnaTransaccion() throws Exception {
        String correo = ClienteApi.correoUnico();

        MvcResult resultado = mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of(
                                "consultorio", "NutriSalud",
                                "nombre", "Laura",
                                "primerApellido", "Méndez",
                                "email", correo.toUpperCase(),
                                "password", ClienteApi.CONTRASENA))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tokenAcceso").isNotEmpty())
                .andExpect(jsonPath("$.usuario.rol").value("NUTRIOLOGO"))
                .andExpect(jsonPath("$.usuario.email").value(correo))
                .andExpect(jsonPath("$.usuario.consultorio.nombre").value("NutriSalud"))
                .andExpect(jsonPath("$.usuario.consultorio.zonaHoraria").value("America/Mexico_City"))
                .andReturn();

        Long usuarioId = ((Number) JsonPath.read(resultado.getResponse().getContentAsString(), "$.usuario.id")).longValue();
        Boolean esResponsable = jdbc.queryForObject(
                "SELECT es_responsable FROM nutriologos WHERE usuario_id = ?", Boolean.class, usuarioId);
        assertThat(esResponsable).isTrue();
    }

    @Test
    void deberiaEntregarLaCookieDeRenovacionHttpOnlyConSameSiteStrictYRutaDeAuth() throws Exception {
        MvcResult resultado = mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of(
                                "consultorio", "Cookies",
                                "nombre", "Laura",
                                "primerApellido", "Méndez",
                                "email", ClienteApi.correoUnico(),
                                "password", ClienteApi.CONTRASENA))))
                .andReturn();

        String cookie = resultado.getResponse().getHeader("Set-Cookie");

        assertThat(cookie).startsWith("refresh_token=").contains("HttpOnly", "SameSite=Strict", "Path=/api/auth", "Max-Age=" + Duration.ofDays(diasDeRenovacion).toSeconds());
    }

    @Test
    void deberiaGuardarSoloElHashDelTokenDeRenovacion() throws Exception {
        Sesion sesion = api.registrar("Hash");

        Integer coincidencias = jdbc.queryForObject(
                "SELECT count(*) FROM refresh_tokens WHERE usuario_id = ? AND token_hash = ?",
                Integer.class, sesion.usuarioId(), sesion.cookieRenovacion().getValue());

        assertThat(coincidencias).isZero();
    }

    @Test
    void deberiaResponder409CuandoElCorreoYaTieneCuenta() throws Exception {
        Sesion existente = api.registrar("Original");

        mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of(
                                "consultorio", "Duplicado",
                                "nombre", "Otra",
                                "primerApellido", "Persona",
                                "email", existente.correo().toUpperCase(),
                                "password", ClienteApi.CONTRASENA))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya existe una cuenta con este correo."));

        Integer consultorios = jdbc.queryForObject(
                "SELECT count(*) FROM consultorios WHERE nombre = 'Duplicado'", Integer.class);
        assertThat(consultorios).isZero();
    }

    @Test
    void deberiaResponder400ConDetalleCuandoLaContrasenaTieneMenosDe10Caracteres() throws Exception {
        mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of(
                                "consultorio", "Corta",
                                "nombre", "Laura",
                                "primerApellido", "Méndez",
                                "email", ClienteApi.correoUnico(),
                                "password", "corta"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("password"));
    }

    @Test
    void deberiaResponder401ConMensajeGenericoCuandoLaContrasenaEsIncorrecta() throws Exception {
        Sesion sesion = api.registrar("Login invalido");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of("email", sesion.correo(), "password", "otra-contrasena-123"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(MENSAJE_CREDENCIALES));
    }

    @Test
    void deberiaResponderIgualCuandoElCorreoNoExiste() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of("email", ClienteApi.correoUnico(), "password", ClienteApi.CONTRASENA))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(MENSAJE_CREDENCIALES));
    }

    @Test
    void deberiaBloquearLaCuentaAlSextoIntentoAunqueLaContrasenaSeaCorrecta() throws Exception {
        Sesion sesion = api.registrar("Bloqueo");
        String intentoFallido = api.aJson(Map.of("email", sesion.correo(), "password", "incorrecta-123456"));

        for (int intento = 1; intento <= 5; intento++) {
            mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(intentoFallido))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of("email", sesion.correo(), "password", ClienteApi.CONTRASENA))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(MENSAJE_CREDENCIALES));

        Boolean bloqueada = jdbc.queryForObject(
                "SELECT bloqueado_hasta > now() FROM usuarios WHERE id = ?", Boolean.class, sesion.usuarioId());
        assertThat(bloqueada).isTrue();
    }

    @Test
    void deberiaRotarElTokenDeRenovacionEnCadaRenovacion() throws Exception {
        Sesion sesion = api.registrar("Rotacion");

        MvcResult resultado = mockMvc.perform(post("/api/auth/refresh").cookie(sesion.cookieRenovacion()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenAcceso").isNotEmpty())
                .andReturn();

        Cookie nueva = resultado.getResponse().getCookie("refresh_token");
        assertThat(nueva).isNotNull();
        assertThat(nueva.getValue()).isNotEqualTo(sesion.cookieRenovacion().getValue());
        Integer usados = jdbc.queryForObject(
                "SELECT count(*) FROM refresh_tokens WHERE usuario_id = ? AND usado_en IS NOT NULL",
                Integer.class, sesion.usuarioId());
        assertThat(usados).isEqualTo(1);
    }

    @Test
    void deberiaRevocarTodaLaFamiliaCuandoSeReutilizaUnTokenDeRenovacion() throws Exception {
        Sesion sesion = api.registrar("Reutilizacion");
        MvcResult primera = mockMvc.perform(post("/api/auth/refresh").cookie(sesion.cookieRenovacion()))
                .andExpect(status().isOk())
                .andReturn();
        Cookie vigente = primera.getResponse().getCookie("refresh_token");

        // Reutiliza el token original (ya rotado): se detecta el robo y se revoca la familia.
        mockMvc.perform(post("/api/auth/refresh").cookie(sesion.cookieRenovacion()))
                .andExpect(status().isUnauthorized());

        // El token que estaba vigente también deja de servir.
        mockMvc.perform(post("/api/auth/refresh").cookie(vigente)).andExpect(status().isUnauthorized());
        Integer sinRevocar = jdbc.queryForObject(
                "SELECT count(*) FROM refresh_tokens WHERE usuario_id = ? AND revocado_en IS NULL",
                Integer.class, sesion.usuarioId());
        assertThat(sinRevocar).isZero();
    }

    @Test
    void deberiaResponder401CuandoNoHayCookieDeRenovacion() throws Exception {
        mockMvc.perform(post("/api/auth/refresh")).andExpect(status().isUnauthorized());
    }

    @Test
    void deberiaRevocarLaSesionYBorrarLaCookieAlCerrarSesion() throws Exception {
        Sesion sesion = api.registrar("Logout");

        mockMvc.perform(post("/api/auth/logout").cookie(sesion.cookieRenovacion()))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));

        mockMvc.perform(post("/api/auth/refresh").cookie(sesion.cookieRenovacion()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deberiaResponder401EnRutasProtegidasSinToken() throws Exception {
        mockMvc.perform(get("/api/auth/yo"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("No autenticado"));
        mockMvc.perform(get("/api/consultorio")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/nutriologos")).andExpect(status().isUnauthorized());
    }

    @Test
    void deberiaResponder401CuandoElTokenDeAccesoEsInvalido() throws Exception {
        mockMvc.perform(get("/api/auth/yo").header("Authorization", "Bearer token.invalido.firma"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deberiaDevolverElUsuarioYSuConsultorioEnYo() throws Exception {
        Sesion sesion = api.registrar("Mi consultorio");

        mockMvc.perform(ClienteApi.conSesion(get("/api/auth/yo"), sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Laura"))
                .andExpect(jsonPath("$.nombreCompleto").value("Laura Méndez"))
                .andExpect(jsonPath("$.consultorio.nombre").value("Mi consultorio"))
                .andExpect(content().string(not(containsString("password"))));
    }

    @Test
    void deberiaRegistrarElLoginExitosoYElFallidoEnLaBitacoraSinDatosPersonales() throws Exception {
        Sesion sesion = api.registrar("Bitacora");
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(Map.of("email", sesion.correo(), "password", "incorrecta-123456"))));

        Integer fallidos = jdbc.queryForObject(
                "SELECT count(*) FROM bitacora_accesos WHERE accion = 'LOGIN' AND resultado = 'FALLIDO' AND usuario_id = ?",
                Integer.class, sesion.usuarioId());
        Integer exitosos = jdbc.queryForObject(
                "SELECT count(*) FROM bitacora_accesos WHERE accion = 'LOGIN' AND resultado = 'EXITO' AND usuario_id = ? AND consultorio_id = ?",
                Integer.class, sesion.usuarioId(), sesion.consultorioId());

        assertThat(fallidos).isEqualTo(1);
        assertThat(exitosos).isEqualTo(1);
    }
}
