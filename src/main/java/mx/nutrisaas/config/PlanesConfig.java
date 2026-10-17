package mx.nutrisaas.config;

import mx.nutrisaas.planes.service.AlergenosProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Habilita el diccionario orientativo de alérgenos ({@code nutrisaas.alergenos}). */
@Configuration
@EnableConfigurationProperties(AlergenosProperties.class)
public class PlanesConfig {}
