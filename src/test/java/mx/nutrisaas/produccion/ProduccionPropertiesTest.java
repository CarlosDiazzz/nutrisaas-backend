package mx.nutrisaas.produccion;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import mx.nutrisaas.config.ProduccionConfig;
import mx.nutrisaas.config.ProduccionProperties;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.validation.ValidationAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.MapPropertySource;

class ProduccionPropertiesTest {

    private static final String SECRETO_LARGO = "a".repeat(40);

    private final ApplicationContextRunner contexto = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(Habilitar.class);

    @Configuration
    @EnableConfigurationProperties(ProduccionProperties.class)
    static class Habilitar {}

    private static Map<String, String> valoresCompletos() {
        Map<String, String> valores = new LinkedHashMap<>();
        valores.put("nutrisaas.produccion.db-url", "jdbc:postgresql://db:5432/nutrisaas");
        valores.put("nutrisaas.produccion.db-user", "nutrisaas");
        valores.put("nutrisaas.produccion.db-password", "una-clave-larga");
        valores.put("nutrisaas.produccion.jwt-secret", SECRETO_LARGO);
        valores.put("nutrisaas.produccion.cors-origenes", "https://app.nutrisaas.mx");
        valores.put("nutrisaas.produccion.smtp-host", "smtp.proveedor.mx");
        valores.put("nutrisaas.produccion.smtp-user", "apikey");
        valores.put("nutrisaas.produccion.smtp-password", "clave-smtp");
        valores.put("nutrisaas.produccion.mail-remitente", "no-responder@nutrisaas.mx");
        valores.put("nutrisaas.produccion.web-url", "https://app.nutrisaas.mx");
        return valores;
    }

    private ApplicationContextRunner con(Map<String, String> valores) {
        return contexto.withInitializer(c -> c.getEnvironment().getPropertySources().addFirst(
                new MapPropertySource("prueba", Map.copyOf(valores))));
    }

    @Test
    void deberiaArrancarConTodasLasVariablesDefinidas() {
        con(valoresCompletos()).run(c -> assertThat(c).hasNotFailed());
    }

    static Stream<String> variables() {
        return Stream.of(
                "db-url", "db-user", "db-password", "jwt-secret", "cors-origenes", "smtp-host", "smtp-user",
                "smtp-password", "mail-remitente", "web-url");
    }

    @ParameterizedTest
    @MethodSource("variables")
    void noDeberiaArrancarSiFaltaUnaVariable(String clave) {
        Map<String, String> valores = valoresCompletos();
        valores.put("nutrisaas.produccion." + clave, "");

        con(valores).run(c -> {
            assertThat(c).hasFailed();
            assertThat(c.getStartupFailure()).hasStackTraceContaining("Falta la variable");
        });
    }

    @Test
    void noDeberiaAceptarUnSecretoJwtCorto() {
        Map<String, String> valores = valoresCompletos();
        valores.put("nutrisaas.produccion.jwt-secret", "corto");

        con(valores).run(c -> assertThat(c.getStartupFailure()).hasStackTraceContaining("al menos 32 caracteres"));
    }

    @Test
    void noDeberiaAceptarOrigenesCorsSinHttps() {
        Map<String, String> valores = valoresCompletos();
        valores.put("nutrisaas.produccion.cors-origenes", "http://localhost:5173");

        con(valores).run(c -> assertThat(c.getStartupFailure()).hasStackTraceContaining("solo admite orígenes https"));
    }

    @Test
    void noDeberiaAceptarUnaDireccionWebSinHttps() {
        Map<String, String> valores = valoresCompletos();
        valores.put("nutrisaas.produccion.web-url", "http://app.nutrisaas.mx");

        con(valores).run(c -> assertThat(c.getStartupFailure()).hasStackTraceContaining("WEB_URL debe ser"));
    }

    @Test
    void deberiaAceptarVariosOrigenesHttps() {
        Map<String, String> valores = valoresCompletos();
        valores.put("nutrisaas.produccion.cors-origenes", "https://a.nutrisaas.mx,https://b.nutrisaas.mx");

        con(valores).run(c -> assertThat(c).hasNotFailed());
    }

    @Test
    void laConfiguracionDeProduccionSoloSeActivaConElPerfilProd() {
        assertThat(ProduccionConfig.class.getAnnotation(Profile.class).value()).containsExactly("prod");
    }
}
