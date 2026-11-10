package mx.nutrisaas.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import java.util.UUID;
import mx.nutrisaas.admin.service.AdministradorService;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Atajos para las pruebas del administrador: crear una cuenta, iniciar sesión y armar peticiones con su token. */
public class ClienteAdmin {

    public static final String CONTRASENA = "contrasena-del-administrador-123";

    /** Sesión de un administrador de prueba. */
    public record SesionAdmin(String correo, Long usuarioId, String tokenAcceso, Cookie cookieRenovacion) {}

    private final MockMvc mockMvc;
    private final ObjectMapper json;
    private final AdministradorService administradores;

    public ClienteAdmin(MockMvc mockMvc, ObjectMapper json, AdministradorService administradores) {
        this.mockMvc = mockMvc;
        this.json = json;
        this.administradores = administradores;
    }

    public static String correoUnico() {
        return "admin-" + UUID.randomUUID() + "@prueba.mx";
    }

    /** Crea un administrador y devuelve su sesión (por el mismo inicio de sesión web que usan los nutriólogos). */
    public SesionAdmin crearYEntrar() throws Exception {
        String correo = correoUnico();
        administradores.crear(correo, CONTRASENA, "Plataforma", "Admin", null);
        return iniciarSesion(correo, CONTRASENA);
    }

    public SesionAdmin iniciarSesion(String correo, String contrasena) throws Exception {
        MvcResult resultado = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", correo, "password", contrasena))))
                .andExpect(status().isOk())
                .andReturn();
        String cuerpo = resultado.getResponse().getContentAsString();
        Number usuarioId = JsonPath.read(cuerpo, "$.usuario.id");
        return new SesionAdmin(
                correo, usuarioId.longValue(), JsonPath.read(cuerpo, "$.tokenAcceso"), resultado.getResponse().getCookie("refresh_token"));
    }

    public static MockHttpServletRequestBuilder conSesion(MockHttpServletRequestBuilder peticion, SesionAdmin sesion) {
        return peticion.header("Authorization", "Bearer " + sesion.tokenAcceso());
    }
}
