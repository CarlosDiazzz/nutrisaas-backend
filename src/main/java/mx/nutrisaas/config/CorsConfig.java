package mx.nutrisaas.config;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/** CORS con orígenes permitidos tomados de {@code CORS_ORIGINS} (separados por coma). */
@Configuration
public class CorsConfig {

    private static final List<String> METODOS_PERMITIDOS =
            List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS");
    private static final long SEGUNDOS_CACHE_PREFLIGHT = 3600;

    private final List<String> origenesPermitidos;

    public CorsConfig(@Value("${nutrisaas.cors.origenes}") List<String> origenesPermitidos) {
        this.origenesPermitidos = origenesPermitidos;
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuracion = new CorsConfiguration();
        configuracion.setAllowedOrigins(origenesPermitidos);
        configuracion.setAllowedMethods(METODOS_PERMITIDOS);
        configuracion.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        // El navegador solo puede leer el nombre del PDF descargado si el encabezado está expuesto.
        configuracion.setExposedHeaders(List.of("Content-Disposition"));
        // El navegador envía la cookie de renovación solo si el origen permite credenciales.
        configuracion.setAllowCredentials(true);
        configuracion.setMaxAge(SEGUNDOS_CACHE_PREFLIGHT);

        UrlBasedCorsConfigurationSource fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration("/**", configuracion);
        return fuente;
    }
}
