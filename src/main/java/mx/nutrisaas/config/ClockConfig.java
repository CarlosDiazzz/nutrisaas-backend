package mx.nutrisaas.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Reloj inyectable: las reglas con tiempo (bloqueos, expiraciones) se prueban con un reloj fijo. */
@Configuration
public class ClockConfig {

    @Bean
    Clock reloj() {
        return Clock.systemUTC();
    }
}
