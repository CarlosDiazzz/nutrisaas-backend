package mx.nutrisaas.produccion;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import mx.nutrisaas.support.ContenedorPostgresConfig;
import mx.nutrisaas.support.CorreoDePruebaConfig;
import mx.nutrisaas.support.ExternoSimuladoInitializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.RequestEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

/**
 * El perfil {@code prod} completo, con servidor real: Swagger y Actuator cerrados, solo health e info, y la IP real
 * del cliente que lee el límite de intentos. Aquí el proxy de confianza es la red de Docker, así que la conexión de la
 * prueba (127.0.0.1) es «desde fuera del proxy» y su X-Forwarded-For no debe creerse.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"test", "prod"})
@ContextConfiguration(initializers = ExternoSimuladoInitializer.class)
@Import({ContenedorPostgresConfig.class, CorreoDePruebaConfig.class})
@TestPropertySource(
        properties = {
            "JWT_SECRET=un-secreto-de-prueba-de-mas-de-treinta-y-dos-caracteres",
            "CORS_ORIGINS=https://app.nutrisaas.test",
            "SMTP_HOST=smtp.prueba.test",
            "SMTP_USER=usuario",
            "SMTP_PASSWORD=clave",
            "MAIL_REMITENTE=no-responder@nutrisaas.test",
            "WEB_URL=https://app.nutrisaas.test",
            "DB_URL=jdbc:postgresql://localhost:5432/prueba",
            "DB_USER=prueba",
            "DB_PASSWORD=prueba",
            "nutrisaas.auth.cookie-segura=true",
            "nutrisaas.invitaciones.max-fallos-por-ip=3"
        })
class PerfilProdIntegrationTest {

    @Autowired
    TestRestTemplate http;

    private ResponseEntity<String> activar(String ipFalsa) {
        HttpHeaders encabezados = new HttpHeaders();
        encabezados.setContentType(MediaType.APPLICATION_JSON);
        if (ipFalsa != null) {
            encabezados.set("X-Forwarded-For", ipFalsa);
        }
        String cuerpo = "{\"email\":\"nadie@prueba.test\",\"codigo\":\"AAAA-AAAA\",\"password\":\"una-contrasena-larga\"}";
        return http.exchange("/api/auth/movil/activar", HttpMethod.POST, new HttpEntity<>(cuerpo, encabezados), String.class);
    }

    @Test
    void swaggerYLasDefinicionesDeLaApiDeberianResponder404() {
        for (String ruta : new String[] {"/swagger-ui.html", "/swagger-ui/index.html", "/v3/api-docs"}) {
            assertThat(http.getForEntity(ruta, String.class).getStatusCode()).as(ruta).isEqualTo(HttpStatus.NOT_FOUND);
        }
    }

    @Test
    void actuatorDeberiaExponerSoloHealthSinDetalles() {
        ResponseEntity<String> salud = http.getForEntity("/actuator/health", String.class);
        assertThat(salud.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(salud.getBody()).isEqualTo("{\"status\":\"UP\"}");
        for (String ruta : new String[] {"/actuator/env", "/actuator/beans", "/actuator/heapdump", "/actuator/mappings"}) {
            assertThat(http.getForEntity(ruta, String.class).getStatusCode().value()).as(ruta).isIn(401, 403, 404);
        }
    }

    @Test
    void infoNoDeberiaMostrarVariablesDeEntorno() {
        ResponseEntity<String> info = http.getForEntity("/actuator/info", String.class);
        assertThat(info.getBody() == null ? "" : info.getBody()).doesNotContain("JWT_SECRET", "SMTP_PASSWORD", "java", "os");
    }

    @Test
    void unXForwardedForFalsoDesdeFueraDelProxyNoDeberiaEsquivarElLimiteDeIntentos() {
        // 3 fallos permitidos por IP: si el encabezado se creyera, cada intento «vendría» de una IP distinta.
        for (int i = 0; i < 3; i++) {
            assertThat(activar("203.0.113." + (10 + i)).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        }

        assertThat(activar("203.0.113.99").getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void lasRespuestasDeErrorNoDeberianTraerMensajesInternos() {
        ResponseEntity<String> respuesta = http.exchange(
                RequestEntity.get(URI.create("/api/no-existe")).build(), String.class);
        assertThat(respuesta.getBody() == null ? "" : respuesta.getBody()).doesNotContain("trace", "Exception");
    }
}
