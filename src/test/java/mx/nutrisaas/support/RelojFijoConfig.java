package mx.nutrisaas.support;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Fija «ahora» en el lunes 15/03/2027 a las 10:00 en Oaxaca (16:00 UTC), el «hoy» de los valores de prueba del
 * Sprint 3. Crea un contexto de Spring aparte, así que solo lo importan las pruebas que lo necesitan.
 */
@TestConfiguration(proxyBeanMethods = false)
public class RelojFijoConfig {

    public static final Instant AHORA = Instant.parse("2027-03-15T16:00:00Z");

    @Bean
    @Primary
    Clock relojFijo() {
        return Clock.fixed(AHORA, ZoneOffset.UTC);
    }
}
