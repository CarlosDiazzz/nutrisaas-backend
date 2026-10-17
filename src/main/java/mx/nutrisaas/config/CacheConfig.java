package mx.nutrisaas.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

/** Habilita {@code @Cacheable} (caché en memoria) para los catálogos que no cambian en tiempo de ejecución. */
@Configuration
@EnableCaching
public class CacheConfig {}
