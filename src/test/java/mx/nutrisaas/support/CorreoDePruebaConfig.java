package mx.nutrisaas.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration(proxyBeanMethods = false)
public class CorreoDePruebaConfig {

    @Bean
    @Primary
    EnviadorCorreoDePrueba enviadorCorreoDePrueba() {
        return new EnviadorCorreoDePrueba();
    }
}
