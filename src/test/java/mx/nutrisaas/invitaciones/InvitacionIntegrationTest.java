package mx.nutrisaas.invitaciones;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import mx.nutrisaas.shared.correo.MensajeCorreo;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.EnviadorCorreoDePrueba;
import mx.nutrisaas.support.PruebaDeIntegracion;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@PruebaDeIntegracion
class InvitacionIntegrationTest {

    private static final String MENSAJE_CODIGO = "El código no es válido o ya venció.";
    private static final String MENSAJE_CREDENCIALES = "Correo o contraseña incorrectos.";
    private static final String CONTRASENA_NUEVA = "mi-contrasena-del-paciente";
    private static final Pattern CODIGO = Pattern.compile("[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}");

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;
    private final EnviadorCorreoDePrueba correo;

    @Autowired
    InvitacionIntegrationTest(MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc, EnviadorCorreoDePrueba correo) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
        this.correo = correo;
    }

    @AfterEach
    void restablecerCorreo() {
        correo.restablecer();
    }

    // ---------- ayudas ----------

    private static String correoUnico() {
        return "paciente-" + UUID.randomUUID() + "@prueba.mx";
    }

    /** Dirección IP propia de cada prueba: el límite de intentos es por IP y el contexto se comparte. */
    private static String ipUnica() {
        return "10." + (int) (Math.random() * 250) + "." + (int) (Math.random() * 250) + "." + (int) (Math.random() * 250);
    }

    private Long crearAna(Sesion sesion, String emailContacto) throws Exception {
        var resultado = mockMvc.perform(ClienteApi.conSesion(post("/api/pacientes"), sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of(
                                "nombre", "Ana", "primerApellido", "López", "segundoApellido", "Ruiz",
                                "fechaNacimiento", "1995-04-10", "sexo", "F", "emailContacto", emailContacto,
                                "consentimiento", true))))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(resultado.getResponse().getContentAsString(), "$.id")).longValue();
    }

    private ResultActions invitar(Sesion sesion, Long pacienteId, String email) throws Exception {
        return mockMvc.perform(ClienteApi.conSesion(post("/api/pacientes/" + pacienteId + "/invitacion"), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(Map.of("email", email))));
    }

    /** El código en claro que llegó por correo (formato XXXX-XXXX). */
    private String codigoEnviadoA(String email) {
        List<MensajeCorreo> enviados = correo.enviadosA(email);
        assertThat(enviados).isNotEmpty();
        Matcher m = CODIGO.matcher(enviados.get(enviados.size() - 1).cuerpoHtml());
        assertThat(m.find()).as("el correo trae el código").isTrue();
        return m.group();
    }

    private ResultActions activar(String email, String codigo, String password, String ip) throws Exception {
        MockHttpServletRequestBuilder peticion = post("/api/auth/movil/activar")
                .with(solicitud -> {
                    solicitud.setRemoteAddr(ip);
                    return solicitud;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(Map.of("email", email, "codigo", codigo, "password", password)));
        return mockMvc.perform(peticion);
    }

    private ResultActions loginMovil(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/movil/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(Map.of("email", email, "password", password))));
    }

    private ResultActions refrescar(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/auth/movil/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(Map.of("refreshToken", refreshToken))));
    }

    private static String leer(ResultActions resultado, String ruta) throws Exception {
        return JsonPath.read(resultado.andReturn().getResponse().getContentAsString(), ruta);
    }

    private static Map<String, Object> claims(String jwt) throws Exception {
        String payload = new String(Base64.getUrlDecoder().decode(jwt.split("\\.")[1]));
        return JsonPath.read(payload, "$");
    }

    // ---------- invitación y activación ----------

    @Test
    void deberiaInvitarAAnaYActivarConElCodigoEnMinusculasYSinGuion() throws Exception {
        Sesion nutriologo = api.registrar("Invitaciones activar");
        String email = correoUnico();
        Long ana = crearAna(nutriologo, email);

        invitar(nutriologo, ana, email)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.venceEn").isNotEmpty());
        String codigo = codigoEnviadoA(email);
        assertThat(correo.enviadosA(email).get(0).cuerpoHtml()).contains("Hola <b>Ana</b>").contains("Laura Méndez");

        ResultActions activacion = activar(email.toUpperCase(), codigo.replace("-", "").toLowerCase(), CONTRASENA_NUEVA, ipUnica())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.expiraEn").value(900));
        Map<String, Object> claims = claims(leer(activacion, "$.accessToken"));
        assertThat(claims).containsEntry("rol", "PACIENTE").containsEntry("consultorioId", (int) nutriologo.consultorioId().longValue());
        assertThat(((Number) claims.get("pacienteId")).longValue()).isEqualTo(ana);

        loginMovil(email, CONTRASENA_NUEVA).andExpect(status().isOk()).andExpect(jsonPath("$.accessToken").isNotEmpty());
        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes/" + ana + "/invitacion"), nutriologo))
                .andExpect(jsonPath("$.estado").value("ACTIVA"))
                .andExpect(jsonPath("$.email").value(email));
        assertThat(jdbc.queryForObject("SELECT rol FROM usuarios WHERE email = ?", String.class, email)).isEqualTo("PACIENTE");
    }

    @Test
    void elCodigoGuardadoDeberiaSerSoloSuHashYNuncaElCodigo() throws Exception {
        Sesion nutriologo = api.registrar("Invitaciones hash");
        String email = correoUnico();
        Long ana = crearAna(nutriologo, email);

        invitar(nutriologo, ana, email).andExpect(status().isOk());
        String codigo = codigoEnviadoA(email);

        String guardado = jdbc.queryForObject("SELECT token_hash FROM invitaciones WHERE paciente_id = ?", String.class, ana);
        assertThat(guardado).hasSize(64).doesNotContain(codigo.replace("-", ""));
    }

    @Test
    void reenviarDeberiaInvalidarElCodigoAnterior() throws Exception {
        Sesion nutriologo = api.registrar("Invitaciones reenviar");
        String email = correoUnico();
        Long ana = crearAna(nutriologo, email);
        invitar(nutriologo, ana, email).andExpect(status().isOk());
        String primero = codigoEnviadoA(email);
        invitar(nutriologo, ana, email).andExpect(status().isOk());
        String segundo = codigoEnviadoA(email);

        assertThat(segundo).isNotEqualTo(primero);
        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM invitaciones WHERE paciente_id = ? AND aceptada_en IS NULL AND revocada_en IS NULL",
                        Integer.class, ana))
                .isEqualTo(1);
        activar(email, primero, CONTRASENA_NUEVA, ipUnica())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(MENSAJE_CODIGO));
        activar(email, segundo, CONTRASENA_NUEVA, ipUnica()).andExpect(status().isOk());
    }

    @Test
    void unCodigoVencidoUsadoORevocadoDeberiaResponder400ConElMismoMensaje() throws Exception {
        Sesion nutriologo = api.registrar("Invitaciones inválidas");
        String email = correoUnico();
        Long ana = crearAna(nutriologo, email);

        // Vencido: se adelanta el vencimiento en la base, porque el reloj de la aplicación es el del sistema.
        invitar(nutriologo, ana, email).andExpect(status().isOk());
        String vencido = codigoEnviadoA(email);
        jdbc.update("UPDATE invitaciones SET expira_en = now() - interval '1 minute' WHERE paciente_id = ?", ana);
        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes/" + ana + "/invitacion"), nutriologo))
                .andExpect(jsonPath("$.estado").value("VENCIDA"));
        activar(email, vencido, CONTRASENA_NUEVA, ipUnica())
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value(MENSAJE_CODIGO));

        // Revocado
        invitar(nutriologo, ana, email).andExpect(status().isOk());
        String revocado = codigoEnviadoA(email);
        mockMvc.perform(ClienteApi.conSesion(delete("/api/pacientes/" + ana + "/invitacion"), nutriologo))
                .andExpect(status().isNoContent());
        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes/" + ana + "/invitacion"), nutriologo))
                .andExpect(jsonPath("$.estado").value("SIN_CUENTA"));
        activar(email, revocado, CONTRASENA_NUEVA, ipUnica())
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value(MENSAJE_CODIGO));

        // Usado
        invitar(nutriologo, ana, email).andExpect(status().isOk());
        String usado = codigoEnviadoA(email);
        activar(email, usado, CONTRASENA_NUEVA, ipUnica()).andExpect(status().isOk());
        activar(email, usado, CONTRASENA_NUEVA, ipUnica())
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value(MENSAJE_CODIGO));
    }

    @Test
    void elCodigoConOtroCorreoOInexistenteDeberiaResponder400ConElMismoMensaje() throws Exception {
        Sesion nutriologo = api.registrar("Invitaciones correo distinto");
        String email = correoUnico();
        Long ana = crearAna(nutriologo, email);
        invitar(nutriologo, ana, email).andExpect(status().isOk());
        String codigo = codigoEnviadoA(email);

        activar(correoUnico(), codigo, CONTRASENA_NUEVA, ipUnica())
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value(MENSAJE_CODIGO));
        activar(email, "AAAA-AAAA", CONTRASENA_NUEVA, ipUnica())
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value(MENSAJE_CODIGO));
    }

    @Test
    void invitarConElCorreoDeOtraCuentaDeberiaResponder409() throws Exception {
        Sesion nutriologo = api.registrar("Invitaciones conflicto");
        Long ana = crearAna(nutriologo, correoUnico());

        invitar(nutriologo, ana, nutriologo.correo())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Este correo ya tiene una cuenta en NutriSaaS."));
        assertThat(correo.enviadosA(nutriologo.correo())).isEmpty();
    }

    @Test
    void restablecerElAccesoDeberiaCambiarLaContrasenaYRevocarLasSesionesAnteriores() throws Exception {
        Sesion nutriologo = api.registrar("Invitaciones restablecer");
        String email = correoUnico();
        Long ana = crearAna(nutriologo, email);
        invitar(nutriologo, ana, email).andExpect(status().isOk());
        ResultActions primera = activar(email, codigoEnviadoA(email), CONTRASENA_NUEVA, ipUnica()).andExpect(status().isOk());
        String refreshViejo = leer(primera, "$.refreshToken");

        // Restablecer solo puede ir al correo de la cuenta existente.
        invitar(nutriologo, ana, correoUnico()).andExpect(status().isUnprocessableEntity());
        invitar(nutriologo, ana, email).andExpect(status().isOk());
        ResultActions segunda = activar(email, codigoEnviadoA(email), "otra-contrasena-nueva", ipUnica()).andExpect(status().isOk());

        loginMovil(email, CONTRASENA_NUEVA).andExpect(status().isUnauthorized());
        loginMovil(email, "otra-contrasena-nueva").andExpect(status().isOk());
        refrescar(refreshViejo).andExpect(status().isUnauthorized());
        refrescar(leer(segunda, "$.refreshToken")).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM usuarios WHERE email = ?", Integer.class, email)).isEqualTo(1);
    }

    @Test
    void elUndecimoIntentoFallidoDeLaMismaIpDeberiaResponder429() throws Exception {
        String ip = ipUnica();
        for (int i = 0; i < 10; i++) {
            activar(correoUnico(), "AAAA-AAAA", CONTRASENA_NUEVA, ip).andExpect(status().isBadRequest());
        }

        activar(correoUnico(), "AAAA-AAAA", CONTRASENA_NUEVA, ip).andExpect(status().isTooManyRequests());
        // Otra IP no se ve afectada.
        activar(correoUnico(), "AAAA-AAAA", CONTRASENA_NUEVA, ipUnica()).andExpect(status().isBadRequest());
    }

    @Test
    void unaActivacionCorrectaNoDeberiaConsumirElCupoDeFallos() throws Exception {
        Sesion nutriologo = api.registrar("Invitaciones cupo");
        String ip = ipUnica();
        for (int i = 0; i < 12; i++) {
            String email = correoUnico();
            Long paciente = crearAna(nutriologo, email);
            invitar(nutriologo, paciente, email).andExpect(status().isOk());
            activar(email, codigoEnviadoA(email), CONTRASENA_NUEVA, ip).andExpect(status().isOk());
        }
    }

    @Test
    void unPacienteDeBajaNoDeberiaPoderActivarSuCuenta() throws Exception {
        Sesion nutriologo = api.registrar("Invitaciones baja");
        String email = correoUnico();
        Long ana = crearAna(nutriologo, email);
        invitar(nutriologo, ana, email).andExpect(status().isOk());
        String codigo = codigoEnviadoA(email);
        mockMvc.perform(ClienteApi.conSesion(delete("/api/pacientes/" + ana), nutriologo)).andExpect(status().isNoContent());

        activar(email, codigo, CONTRASENA_NUEVA, ipUnica()).andExpect(status().isBadRequest());
        invitar(nutriologo, ana, email).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void unaFallaDelCorreoDeberiaResponder503YConservarLaInvitacionAnterior() throws Exception {
        Sesion nutriologo = api.registrar("Invitaciones correo falla");
        String email = correoUnico();
        Long ana = crearAna(nutriologo, email);
        invitar(nutriologo, ana, email).andExpect(status().isOk());
        String vigente = codigoEnviadoA(email);

        correo.simularFalla(true);
        invitar(nutriologo, ana, email)
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("No pudimos enviar el correo de invitación. Intenta de nuevo."));
        correo.simularFalla(false);

        activar(email, vigente, CONTRASENA_NUEVA, ipUnica()).andExpect(status().isOk());
    }

    @Test
    void elEstadoDeLaCuentaDeberiaSerSinCuentaYProponerElCorreoDeContacto() throws Exception {
        Sesion nutriologo = api.registrar("Invitaciones estado");
        String contacto = correoUnico();
        Long ana = crearAna(nutriologo, contacto);

        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes/" + ana + "/invitacion"), nutriologo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("SIN_CUENTA"))
                .andExpect(jsonPath("$.emailSugerido").value(contacto));
    }

    @Test
    void unNutriologoNoDeberiaInvitarNiVerPacientesDeOtroConsultorio() throws Exception {
        Sesion a = api.registrar("Invitaciones aislamiento A");
        Sesion b = api.registrar("Invitaciones aislamiento B");
        Long anaDeA = crearAna(a, correoUnico());

        invitar(b, anaDeA, correoUnico()).andExpect(status().isNotFound());
        mockMvc.perform(ClienteApi.conSesion(get("/api/pacientes/" + anaDeA + "/invitacion"), b)).andExpect(status().isNotFound());
        mockMvc.perform(ClienteApi.conSesion(delete("/api/pacientes/" + anaDeA + "/invitacion"), b)).andExpect(status().isNotFound());
    }

    @Test
    void laValidacionDeLaSolicitudDeberiaResponder400() throws Exception {
        Sesion nutriologo = api.registrar("Invitaciones validación");
        Long ana = crearAna(nutriologo, correoUnico());

        invitar(nutriologo, ana, "no-es-un-correo").andExpect(status().isBadRequest());
        activar(correoUnico(), "AAAA-AAAA", "corta", ipUnica()).andExpect(status().isBadRequest());
    }

    // ---------- inicio de sesión móvil ----------

    private String pacienteActivado(Sesion nutriologo, String email) throws Exception {
        Long id = crearAna(nutriologo, email);
        invitar(nutriologo, id, email).andExpect(status().isOk());
        return leer(activar(email, codigoEnviadoA(email), CONTRASENA_NUEVA, ipUnica()).andExpect(status().isOk()), "$.refreshToken");
    }

    @Test
    void elRefreshMovilDeberiaRotarElTokenYDetectarLaReutilizacion() throws Exception {
        Sesion nutriologo = api.registrar("Móvil refresh");
        String email = correoUnico();
        String inicial = pacienteActivado(nutriologo, email);

        ResultActions rotado = refrescar(inicial).andExpect(status().isOk()).andExpect(jsonPath("$.accessToken").isNotEmpty());
        String segundo = leer(rotado, "$.refreshToken");
        assertThat(segundo).isNotEqualTo(inicial);

        // Reutilizar el token ya usado revoca toda la familia: tampoco sirve el nuevo.
        refrescar(inicial).andExpect(status().isUnauthorized());
        refrescar(segundo).andExpect(status().isUnauthorized());
    }

    @Test
    void elRefreshMovilConUnTokenDesconocidoDeberiaResponder401() throws Exception {
        refrescar("token-inventado").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Tu sesión expiró. Inicia sesión de nuevo."));
        mockMvc.perform(post("/api/auth/movil/refresh").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void elLogoutMovilDeberiaRevocarLaSesion() throws Exception {
        Sesion nutriologo = api.registrar("Móvil logout");
        String email = correoUnico();
        pacienteActivado(nutriologo, email);
        ResultActions login = loginMovil(email, CONTRASENA_NUEVA).andExpect(status().isOk());
        String acceso = leer(login, "$.accessToken");
        String refresh = leer(login, "$.refreshToken");

        mockMvc.perform(post("/api/auth/movil/logout")
                        .header("Authorization", "Bearer " + acceso)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of("refreshToken", refresh))))
                .andExpect(status().isNoContent());

        refrescar(refresh).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/movil/logout").contentType(MediaType.APPLICATION_JSON).content(api.aJson(Map.of("refreshToken", refresh))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void elLoginMovilDeUnNutriologoDeberiaResponder403ConElMensajeDeLaApp() throws Exception {
        Sesion nutriologo = api.registrar("Móvil rol");

        loginMovil(nutriologo.correo(), ClienteApi.CONTRASENA)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Esta aplicación es para pacientes; ingresa a NutriSaaS desde la web."));
        // Con credenciales incorrectas no se revela el rol.
        loginMovil(nutriologo.correo(), "contrasena-equivocada")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(MENSAJE_CREDENCIALES));
    }

    @Test
    void tras5IntentosFallidosElLoginMovilDeberiaBloquearLaCuenta() throws Exception {
        Sesion nutriologo = api.registrar("Móvil bloqueo");
        String email = correoUnico();
        pacienteActivado(nutriologo, email);

        for (int i = 0; i < 5; i++) {
            loginMovil(email, "incorrecta-" + i).andExpect(status().isUnauthorized());
        }
        // Bloqueada: ni la contraseña correcta entra.
        loginMovil(email, CONTRASENA_NUEVA).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.detail").value(MENSAJE_CREDENCIALES));
    }

    @Test
    void elTokenDeUnPacienteNoDeberiaRenovarLaSesionWebNiAlReves() throws Exception {
        Sesion nutriologo = api.registrar("Móvil cruce");
        String email = correoUnico();
        String refreshDePaciente = pacienteActivado(nutriologo, email);

        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refresh_token", refreshDePaciente)))
                .andExpect(status().isUnauthorized());
        refrescar(nutriologo.cookieRenovacion().getValue()).andExpect(status().isUnauthorized());
        // El login web tampoco admite cuentas de paciente.
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of("email", email, "password", CONTRASENA_NUEVA))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void laBitacoraDeberiaRegistrarLaInvitacionLaActivacionYElLoginMovil() throws Exception {
        Sesion nutriologo = api.registrar("Móvil bitácora");
        String email = correoUnico();
        pacienteActivado(nutriologo, email);
        loginMovil(email, "incorrecta").andExpect(status().isUnauthorized());
        loginMovil(email, CONTRASENA_NUEVA).andExpect(status().isOk());

        List<String> acciones = jdbc.queryForList(
                "SELECT accion || ':' || resultado FROM bitacora_accesos WHERE consultorio_id = ? OR usuario_id = "
                        + "(SELECT id FROM usuarios WHERE email = ?)",
                String.class, nutriologo.consultorioId(), email);
        assertThat(acciones).contains("INVITAR_PACIENTE:EXITO", "ACTIVAR_CUENTA_PACIENTE:EXITO", "LOGIN_MOVIL:EXITO", "LOGIN_MOVIL:FALLIDO");
    }
}
