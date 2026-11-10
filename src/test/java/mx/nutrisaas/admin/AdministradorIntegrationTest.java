package mx.nutrisaas.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import mx.nutrisaas.admin.service.AdministradorService;
import mx.nutrisaas.auth.security.JwtService;
import mx.nutrisaas.shared.exception.ConflictoException;
import mx.nutrisaas.shared.exception.SolicitudInvalidaException;
import mx.nutrisaas.shared.tenant.UsuarioAutenticado;
import mx.nutrisaas.support.ClienteAdmin;
import mx.nutrisaas.support.ClienteAdmin.SesionAdmin;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.PruebaDeIntegracion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** El administrador inicia sesión por el mismo endpoint web, con JWT sin consultorio y el mismo bloqueo por intentos. */
@PruebaDeIntegracion
class AdministradorIntegrationTest {

    private static final String MENSAJE_CREDENCIALES = "Correo o contraseña incorrectos.";

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final ClienteApi api;
    private final ClienteAdmin clienteAdmin;
    private final AdministradorService administradores;
    private final JwtService jwtService;

    @Autowired
    AdministradorIntegrationTest(
            MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc, AdministradorService administradores, JwtService jwtService) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.json = json;
        this.api = new ClienteApi(mockMvc, json);
        this.clienteAdmin = new ClienteAdmin(mockMvc, json, administradores);
        this.administradores = administradores;
        this.jwtService = jwtService;
    }

    private org.springframework.test.web.servlet.ResultActions iniciar(String correo, String contrasena) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", correo, "password", contrasena))));
    }

    @Test
    void unAdministradorDeberiaIniciarSesionEnElLoginWebConUnJwtSinConsultorio() throws Exception {
        String correo = ClienteAdmin.correoUnico();
        administradores.crear(correo, ClienteAdmin.CONTRASENA, "Plataforma", "Admin", null);

        String cuerpo = iniciar(correo, ClienteAdmin.CONTRASENA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.rol").value("ADMIN"))
                .andExpect(jsonPath("$.usuario.nombre").value("Plataforma"))
                .andExpect(jsonPath("$.usuario.nombreCompleto").value("Plataforma Admin"))
                .andExpect(jsonPath("$.usuario.consultorio").doesNotExist())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String token = com.jayway.jsonpath.JsonPath.read(cuerpo, "$.tokenAcceso");
        UsuarioAutenticado usuario = jwtService.validar(token).orElseThrow();
        assertThat(usuario.rol()).isEqualTo("ADMIN");
        assertThat(usuario.consultorioId()).as("el JWT del administrador no lleva consultorio").isNull();
        assertThat(usuario.pacienteId()).isNull();
    }

    @Test
    void elInicioDeSesionDeberiaQuedarEnLaBitacoraComoAdminLoginSinConsultorio() throws Exception {
        SesionAdmin sesion = clienteAdmin.crearYEntrar();

        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM bitacora_accesos WHERE accion = 'ADMIN_LOGIN' AND resultado = 'EXITO' "
                                + "AND usuario_id = ? AND consultorio_id IS NULL",
                        Integer.class, sesion.usuarioId()))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM bitacora_accesos WHERE accion = 'LOGIN' AND usuario_id = ?", Integer.class, sesion.usuarioId()))
                .as("no se registra como LOGIN de un nutriólogo")
                .isZero();
    }

    @Test
    void unaContrasenaIncorrectaDeberiaResponder401YQuedarComoAdminLoginFallido() throws Exception {
        SesionAdmin sesion = clienteAdmin.crearYEntrar();

        iniciar(sesion.correo(), "otra-contrasena-equivocada")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(MENSAJE_CREDENCIALES));

        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM bitacora_accesos WHERE accion = 'ADMIN_LOGIN' AND resultado = 'FALLIDO' AND usuario_id = ?",
                        Integer.class, sesion.usuarioId()))
                .isEqualTo(1);
    }

    @Test
    void deberiaBloquearLaCuentaAlSextoIntentoAunqueLaContrasenaSeaCorrectaComoConUnNutriologo() throws Exception {
        SesionAdmin sesion = clienteAdmin.crearYEntrar();

        for (int intento = 1; intento <= 5; intento++) {
            iniciar(sesion.correo(), "incorrecta-123456").andExpect(status().isUnauthorized());
        }

        iniciar(sesion.correo(), ClienteAdmin.CONTRASENA)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(MENSAJE_CREDENCIALES));
        assertThat(jdbc.queryForObject("SELECT bloqueado_hasta > now() FROM usuarios WHERE id = ?", Boolean.class, sesion.usuarioId()))
                .isTrue();
    }

    @Test
    void elTokenDeRenovacionDelAdministradorDeberiaRenovarLaSesionComoAdministrador() throws Exception {
        SesionAdmin sesion = clienteAdmin.crearYEntrar();

        mockMvc.perform(post("/api/auth/refresh").cookie(sesion.cookieRenovacion()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.rol").value("ADMIN"))
                .andExpect(jsonPath("$.usuario.consultorio").doesNotExist());
        // El token de renovación se rota: reutilizar el anterior revoca la sesión completa.
        mockMvc.perform(post("/api/auth/refresh").cookie(sesion.cookieRenovacion())).andExpect(status().isUnauthorized());
    }

    @Test
    void cerrarSesionDeberiaRevocarElTokenDeRenovacion() throws Exception {
        SesionAdmin sesion = clienteAdmin.crearYEntrar();

        mockMvc.perform(post("/api/auth/logout").cookie(sesion.cookieRenovacion())).andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/refresh").cookie(sesion.cookieRenovacion())).andExpect(status().isUnauthorized());
    }

    @Test
    void yoDeberiaResponderConLosDatosDelAdministradorSinConsultorio() throws Exception {
        SesionAdmin sesion = clienteAdmin.crearYEntrar();

        mockMvc.perform(ClienteAdmin.conSesion(get("/api/auth/yo"), sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("ADMIN"))
                .andExpect(jsonPath("$.email").value(sesion.correo()))
                .andExpect(jsonPath("$.nombreCompleto").value("Plataforma Admin"))
                .andExpect(jsonPath("$.consultorio").doesNotExist());
    }

    @Test
    void yoDeUnNutriologoDeberiaSeguirDandoSuConsultorio() throws Exception {
        Sesion nutriologo = api.registrar("Yo del nutriólogo");

        mockMvc.perform(ClienteApi.conSesion(get("/api/auth/yo"), nutriologo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("NUTRIOLOGO"))
                .andExpect(jsonPath("$.consultorio.nombre").value("Yo del nutriólogo"));
    }

    @Test
    void unAdministradorNoDeberiaEntrarAlLoginMovilNiSuTokenAlAreaDelNutriologo() throws Exception {
        SesionAdmin sesion = clienteAdmin.crearYEntrar();

        mockMvc.perform(post("/api/auth/movil/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", sesion.correo(), "password", ClienteAdmin.CONTRASENA))))
                .andExpect(status().isForbidden());
        // Sin consultorio, las rutas del nutriólogo no truenan: responden 403 por el rol.
        mockMvc.perform(ClienteAdmin.conSesion(get("/api/pacientes"), sesion)).andExpect(status().isForbidden());
        mockMvc.perform(ClienteAdmin.conSesion(get("/api/suscripcion"), sesion)).andExpect(status().isForbidden());
    }

    @Test
    void laContrasenaDeUnAdministradorDeberiaTenerAlMenosCatorceCaracteres() {
        assertThatThrownBy(() -> administradores.crear(ClienteAdmin.correoUnico(), "1234567890123", "Plataforma", "Admin", null))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessageContaining("14 caracteres");
    }

    @Test
    void dosAdministradoresNoDeberianCompartirCorreo() {
        String correo = ClienteAdmin.correoUnico();
        administradores.crear(correo, ClienteAdmin.CONTRASENA, "Plataforma", "Admin", null);

        assertThatThrownBy(() -> administradores.crear(correo, ClienteAdmin.CONTRASENA, "Otro", "Admin", null))
                .isInstanceOf(ConflictoException.class);
    }

    @Test
    void laContrasenaDelAdministradorDeberiaGuardarseCifradaConArgon2() throws Exception {
        SesionAdmin sesion = clienteAdmin.crearYEntrar();

        String hash = jdbc.queryForObject("SELECT password_hash FROM usuarios WHERE id = ?", String.class, sesion.usuarioId());

        assertThat(hash).startsWith("{argon2}").doesNotContain(ClienteAdmin.CONTRASENA);
    }

    @Test
    void noExisteRegistroPublicoDeAdministradores() throws Exception {
        mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "consultorio", "Intento",
                                "nombre", "Alguien",
                                "primerApellido", "Admin",
                                "email", ClienteAdmin.correoUnico(),
                                "password", ClienteAdmin.CONTRASENA,
                                "rol", "ADMIN"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.usuario.rol").value("NUTRIOLOGO"));
    }
}
