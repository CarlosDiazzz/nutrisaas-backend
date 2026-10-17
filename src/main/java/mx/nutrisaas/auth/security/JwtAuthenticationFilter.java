package mx.nutrisaas.auth.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import mx.nutrisaas.shared.tenant.UsuarioAutenticado;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Lee {@code Authorization: Bearer <jwt>} y, si es válido, deja al usuario en el
 * {@code SecurityContext}. Sin token válido la petición sigue anónima y la
 * configuración de seguridad responde 401 en las rutas protegidas.
 *
 * <p>No es un bean: lo crea {@code SecurityConfig} para que no se registre dos veces en el contenedor.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String PREFIJO_BEARER = "Bearer ";

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest peticion, HttpServletResponse respuesta, FilterChain cadena)
            throws ServletException, IOException {
        String encabezado = peticion.getHeader(HttpHeaders.AUTHORIZATION);
        if (encabezado != null && encabezado.startsWith(PREFIJO_BEARER)) {
            jwtService.validar(encabezado.substring(PREFIJO_BEARER.length())).ifPresent(this::autenticar);
        }
        cadena.doFilter(peticion, respuesta);
    }

    private void autenticar(UsuarioAutenticado usuario) {
        var autoridades = List.of(new SimpleGrantedAuthority("ROLE_" + usuario.rol()));
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(usuario, null, autoridades));
    }
}
