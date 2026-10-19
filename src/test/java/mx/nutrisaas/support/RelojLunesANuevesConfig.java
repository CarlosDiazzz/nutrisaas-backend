package mx.nutrisaas.support;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Fija «ahora» en el lunes 15/03/2027 a las 9:00 en Oaxaca (15:00 UTC): la hora del recordatorio semanal de peso.
 * Crea un contexto de Spring aparte.
 */
@TestConfiguration(proxyBeanMethods = false)
public class RelojLunesANuevesConfig {

    public static final Instant AHORA = Instant.parse("2027-03-15T15:00:00Z");

    @Bean
    @Primary
    Clock relojLunesANueves() {
        return Clock.fixed(AHORA, ZoneOffset.UTC);
    }
}
