package mx.nutrisaas.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import mx.nutrisaas.support.ClienteApi.Sesion;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Atajos para probar la app del paciente: invitar, activar la cuenta con el código del correo y armar peticiones. */
public class ClientePaciente {

    public static final String CONTRASENA = "contrasena-del-paciente";
    private static final Pattern CODIGO = Pattern.compile("[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}");

    /** Sesión móvil de un paciente de prueba. */
    public record SesionPaciente(String correo, String accessToken, String refreshToken) {}

    private final MockMvc mockMvc;
    private final ObjectMapper json;
    private final EnviadorCorreoDePrueba correo;

    public ClientePaciente(MockMvc mockMvc, ObjectMapper json, EnviadorCorreoDePrueba correo) {
        this.mockMvc = mockMvc;
        this.json = json;
        this.correo = correo;
    }

    /** Invita al paciente desde la sesión del nutriólogo y activa su cuenta con el código que llegó por correo. */
    public SesionPaciente activar(Sesion nutriologo, Long pacienteId) throws Exception {
        String email = "paciente-" + UUID.randomUUID() + "@prueba.mx";
        mockMvc.perform(ClienteApi.conSesion(post("/api/pacientes/" + pacienteId + "/invitacion"), nutriologo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", email))))
                .andExpect(status().isOk());
        Matcher codigo = CODIGO.matcher(correo.enviadosA(email).get(0).cuerpoHtml());
        codigo.find();
        String cuerpo = mockMvc.perform(post("/api/auth/movil/activar")
                        .with(solicitud -> {
                            solicitud.setRemoteAddr("10." + (int) (Math.random() * 250) + ".0." + (int) (Math.random() * 250));
                            return solicitud;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", email, "codigo", codigo.group(), "password", CONTRASENA))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return new SesionPaciente(email, JsonPath.read(cuerpo, "$.accessToken"), JsonPath.read(cuerpo, "$.refreshToken"));
    }

    /** Agrega el encabezado {@code Authorization: Bearer} de la sesión móvil a la petición. */
    public static MockHttpServletRequestBuilder conSesion(MockHttpServletRequestBuilder peticion, SesionPaciente sesion) {
        return peticion.header("Authorization", "Bearer " + sesion.accessToken());
    }
}
