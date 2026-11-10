package mx.nutrisaas.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashMap;
import java.util.Map;
import mx.nutrisaas.auth.security.JwtAuthenticationFilter;
import mx.nutrisaas.auth.security.JwtService;
import mx.nutrisaas.auth.security.ManejadorErroresSeguridad;
import mx.nutrisaas.suscripciones.filtro.SuscripcionFiltro;
import mx.nutrisaas.suscripciones.service.SituacionSuscripcionService;
import mx.nutrisaas.usuario.domain.RolUsuario;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/** API sin estado protegida con JWT de acceso; el refresh token viaja en una cookie httpOnly. */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final String[] RUTAS_PUBLICAS = {
        "/actuator/health", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**"
    };
    private static final String[] RUTAS_AUTH_PUBLICAS = {
        "/api/auth/registro",
        "/api/auth/login",
        "/api/auth/refresh",
        "/api/auth/logout",
        "/api/auth/movil/activar",
        "/api/auth/movil/login",
        "/api/auth/movil/refresh"
    };
    private static final String RUTAS_DEL_PACIENTE = "/api/paciente/**";
    private static final String RUTAS_DEL_ADMINISTRADOR = "/api/admin/**";
    private static final String RUTA_YO = "/api/auth/yo";
    private static final String RUTA_LOGOUT_MOVIL = "/api/auth/movil/logout";
    private static final String CODIFICADOR_PREDETERMINADO = "argon2";

    @Bean
    SecurityFilterChain filtroDeSeguridad(
            HttpSecurity http,
            JwtService jwtService,
            ObjectMapper mapeadorJson,
            SituacionSuscripcionService situaciones,
            @Value("${nutrisaas.suscripcion.correo-soporte}") String correoDeSoporte)
            throws Exception {
        ManejadorErroresSeguridad manejadorErrores = new ManejadorErroresSeguridad(mapeadorJson);
        // CSRF se deshabilita porque la API es stateless y el JWT viaja en un encabezado, no en una cookie.
        // La cookie de renovación es SameSite=Strict y solo se envía a /api/auth.
        http.csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e.authenticationEntryPoint(manejadorErrores).accessDeniedHandler(manejadorErrores))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(RUTAS_PUBLICAS).permitAll()
                        .requestMatchers(HttpMethod.POST, RUTAS_AUTH_PUBLICAS).permitAll()
                        // Roles separados en ambos sentidos: las rutas del paciente solo para PACIENTE y todo lo demás
                        // solo para el personal. Así un PACIENTE recibe 403 aunque la petición no valide.
                        .requestMatchers(RUTAS_DEL_PACIENTE).hasRole(RolUsuario.PACIENTE.name())
                        .requestMatchers(HttpMethod.POST, RUTA_LOGOUT_MOVIL).hasRole(RolUsuario.PACIENTE.name())
                        // Los tres roles quedan separados: /api/admin/** solo para ADMIN, /api/paciente/** solo para PACIENTE y
                        // todo lo demás solo para el personal del consultorio. Un ADMIN no abre rutas del nutriólogo.
                        .requestMatchers(RUTAS_DEL_ADMINISTRADOR).hasRole(RolUsuario.ADMIN.name())
                        .requestMatchers(HttpMethod.GET, RUTA_YO).hasAnyRole(RolUsuario.NUTRIOLOGO.name(), RolUsuario.ADMIN.name())
                        .anyRequest().hasRole(RolUsuario.NUTRIOLOGO.name()))
                .addFilterBefore(new JwtAuthenticationFilter(jwtService), UsernamePasswordAuthenticationFilter.class)
                // Después de autorizar: solo las peticiones permitidas llegan a decidir si la suscripción lo permite.
                .addFilterAfter(new SuscripcionFiltro(situaciones, mapeadorJson, correoDeSoporte), AuthorizationFilter.class);
        return http.build();
    }

    /** Argon2id para las contraseñas nuevas; los prefijos permiten migrar hashes antiguos (bcrypt). */
    @Bean
    PasswordEncoder passwordEncoder() {
        Map<String, PasswordEncoder> codificadores = new HashMap<>();
        codificadores.put(CODIFICADOR_PREDETERMINADO, Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8());
        codificadores.put("bcrypt", new BCryptPasswordEncoder());
        return new DelegatingPasswordEncoder(CODIFICADOR_PREDETERMINADO, codificadores);
    }
}
