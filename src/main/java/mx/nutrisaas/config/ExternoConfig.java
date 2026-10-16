package mx.nutrisaas.config;

import mx.nutrisaas.catalogo.externo.ExternoProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Habilita la configuración tipada de las fuentes externas de alimentos. */
@Configuration
@EnableConfigurationProperties(ExternoProperties.class)
public class ExternoConfig {}
