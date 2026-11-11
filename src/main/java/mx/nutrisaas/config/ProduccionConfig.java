package mx.nutrisaas.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Activa y valida {@link ProduccionProperties} únicamente en producción. */
@Configuration
@Profile("prod")
@EnableConfigurationProperties(ProduccionProperties.class)
public class ProduccionConfig {}
