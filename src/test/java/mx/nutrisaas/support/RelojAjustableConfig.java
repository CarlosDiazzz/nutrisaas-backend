package mx.nutrisaas.support;

import java.time.Instant;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Reloj movible que arranca en el domingo 08/11/2026 a las 10:00 en Oaxaca (16:00 UTC), el «hoy» de los valores de
 * prueba del Sprint 4. Crea un contexto de Spring aparte: solo lo importan las pruebas que lo necesitan.
 */
@TestConfiguration(proxyBeanMethods = false)
public class RelojAjustableConfig {

    /** 08/11/2026 10:00 en America/Mexico_City (UTC−6, sin horario de verano). */
    public static final Instant HOY_A_LAS_DIEZ = Instant.parse("2026-11-08T16:00:00Z");

    @Bean
    @Primary
    RelojAjustable relojAjustable() {
        return new RelojAjustable(HOY_A_LAS_DIEZ);
    }
}
