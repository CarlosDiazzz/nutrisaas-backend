package mx.nutrisaas.produccion;

import static org.assertj.core.api.Assertions.assertThat;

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
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

/** Detrás de Caddy: la conexión llega de un proxy de confianza, así que sí se usa la IP del cliente. */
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
            // El proxy de la prueba es la propia máquina (en producción, la red de Docker).
            "PROXY_CONFIABLE=127\\.0\\.0\\.1|0:0:0:0:0:0:0:1|::1",
            "nutrisaas.invitaciones.max-fallos-por-ip=3"
        })
class ProxyDeConfianzaIntegrationTest {

    @Autowired
    TestRestTemplate http;

    private HttpStatus activar(String ipDelCliente) {
        HttpHeaders encabezados = new HttpHeaders();
        encabezados.setContentType(MediaType.APPLICATION_JSON);
        encabezados.set("X-Forwarded-For", ipDelCliente);
        String cuerpo = "{\"email\":\"nadie@prueba.test\",\"codigo\":\"AAAA-AAAA\",\"password\":\"una-contrasena-larga\"}";
        ResponseEntity<String> r = http.exchange("/api/auth/movil/activar", HttpMethod.POST, new HttpEntity<>(cuerpo, encabezados), String.class);
        return HttpStatus.valueOf(r.getStatusCode().value());
    }

    @Test
    void deberiaContarLosFallosPorLaIpDelClienteQueInformaElProxy() {
        for (int i = 0; i < 3; i++) {
            assertThat(activar("198.51.100.7")).isEqualTo(HttpStatus.BAD_REQUEST);
        }

        assertThat(activar("198.51.100.7")).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        // Otro cliente detrás del mismo proxy no sufre el bloqueo del primero.
        assertThat(activar("198.51.100.8")).isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
