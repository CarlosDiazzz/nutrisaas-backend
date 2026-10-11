package mx.nutrisaas.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Atajos para las pruebas de integración: registrar consultorios, iniciar sesión y armar peticiones. */
public class ClienteApi {

    public static final String CONTRASENA = "contrasena-de-prueba-123";

    /** Sesión de un nutriólogo de prueba. */
    public record Sesion(String correo, Long usuarioId, Long consultorioId, String tokenAcceso, Cookie cookieRenovacion) {}

    private final MockMvc mockMvc;
    private final ObjectMapper json;

    public ClienteApi(MockMvc mockMvc, ObjectMapper json) {
        this.mockMvc = mockMvc;
        this.json = json;
    }

    public static String correoUnico() {
        return "nutri-" + UUID.randomUUID() + "@prueba.mx";
    }

    /** Registra un consultorio nuevo con su nutriólogo responsable y devuelve la sesión iniciada. */
    public Sesion registrar(String nombreConsultorio) throws Exception {
        String correo = correoUnico();
        MvcResult resultado = mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "consultorio", nombreConsultorio,
                                "nombre", "Laura",
                                "primerApellido", "Méndez",
                                "email", correo,
                                "password", CONTRASENA))))
                .andExpect(status().isCreated())
                .andReturn();
        return aSesion(correo, resultado);
    }

    public Sesion iniciarSesion(String correo) throws Exception {
        MvcResult resultado = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", correo, "password", CONTRASENA))))
                .andExpect(status().isOk())
                .andReturn();
        return aSesion(correo, resultado);
    }

    /** Da de alta un paciente en el consultorio de la sesión y devuelve su id. */
    public Long crearPaciente(Sesion sesion, String nombre, String primerApellido) throws Exception {
        return crearPaciente(sesion, nombre, primerApellido, "1990-05-20");
    }

    public Long crearPaciente(Sesion sesion, String nombre, String primerApellido, String fechaNacimiento)
            throws Exception {
        MvcResult resultado = mockMvc.perform(conSesion(post("/api/pacientes"), sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "nombre", nombre,
                                "primerApellido", primerApellido,
                                "fechaNacimiento", fechaNacimiento,
                                "sexo", "F",
                                "consentimiento", true))))
                .andExpect(status().isCreated())
                .andReturn();
        Number id = JsonPath.read(resultado.getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    /** Agrega el encabezado {@code Authorization: Bearer} de la sesión a la petición. */
    public static MockHttpServletRequestBuilder conSesion(MockHttpServletRequestBuilder peticion, Sesion sesion) {
        return peticion.header("Authorization", "Bearer " + sesion.tokenAcceso());
    }

    public String aJson(Object objeto) throws Exception {
        return json.writeValueAsString(objeto);
    }

    private Sesion aSesion(String correo, MvcResult resultado) throws Exception {
        String cuerpo = resultado.getResponse().getContentAsString();
        Number usuarioId = JsonPath.read(cuerpo, "$.usuario.id");
        Number consultorioId = JsonPath.read(cuerpo, "$.usuario.consultorio.id");
        return new Sesion(
                correo,
                usuarioId.longValue(),
                consultorioId.longValue(),
                JsonPath.read(cuerpo, "$.tokenAcceso"),
                resultado.getResponse().getCookie("refresh_token"));
    }
}
