package mx.nutrisaas.suscripciones.filtro;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import mx.nutrisaas.shared.exception.ErrorConCodigoException;
import mx.nutrisaas.shared.tenant.UsuarioAutenticado;
import mx.nutrisaas.suscripciones.domain.ConsultorioSuspendidoException;
import mx.nutrisaas.suscripciones.domain.EstadoSuscripcion;
import mx.nutrisaas.suscripciones.domain.SuscripcionVencidaException;
import mx.nutrisaas.suscripciones.service.SituacionSuscripcionService;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Aplica la situación de la suscripción a los nutriólogos, después de autenticarlos y autorizarlos:
 *
 * <ul>
 *   <li>consultorio suspendido: rechaza cualquier petición aunque su token siga vigente;
 *   <li>suscripción vencida (solo lectura): rechaza {@code POST}, {@code PUT}, {@code PATCH} y {@code DELETE}.
 * </ul>
 *
 * <p>No afecta a pacientes ni a administradores, y deja pasar {@code /api/auth/**} (para cerrar sesión) y
 * {@code /api/suscripcion/**} (para ver el plan y pedir el cambio). Los {@code GET} nunca se bloquean por vencimiento y
 * no se borra ningún dato. No es un bean: lo crea {@code SecurityConfig}.
 */
public class SuscripcionFiltro extends OncePerRequestFilter {

    private static final String ROL_NUTRIOLOGO = "NUTRIOLOGO";
    private static final String PREFIJO_AUTH = "/api/auth/";
    private static final String PREFIJO_SUSCRIPCION = "/api/suscripcion";
    private static final Set<String> METODOS_DE_ESCRITURA = Set.of("POST", "PUT", "PATCH", "DELETE");

    private final SituacionSuscripcionService situaciones;
    private final ObjectMapper mapeadorJson;
    private final String correoDeSoporte;

    public SuscripcionFiltro(SituacionSuscripcionService situaciones, ObjectMapper mapeadorJson, String correoDeSoporte) {
        this.situaciones = situaciones;
        this.mapeadorJson = mapeadorJson;
        this.correoDeSoporte = correoDeSoporte;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse respuesta, FilterChain cadena)
            throws ServletException, IOException {
        ErrorConCodigoException rechazo = rechazoPara(peticion);
        if (rechazo == null) {
            cadena.doFilter(peticion, respuesta);
            return;
        }
        respuesta.setStatus(rechazo.getEstado().value());
        respuesta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        mapeadorJson.writeValue(respuesta.getOutputStream(), rechazo.aProblema());
    }

    private ErrorConCodigoException rechazoPara(HttpServletRequest peticion) {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion == null
                || !(autenticacion.getPrincipal() instanceof UsuarioAutenticado usuario)
                || !ROL_NUTRIOLOGO.equals(usuario.rol())
                || usuario.consultorioId() == null) {
            return null;
        }
        String ruta = peticion.getRequestURI();
        if (ruta.startsWith(PREFIJO_AUTH)) {
            return null;
        }
        EstadoSuscripcion estado = situaciones.obtener(usuario.consultorioId());
        return switch (estado.situacion()) {
            case SUSPENDIDO -> new ConsultorioSuspendidoException(correoDeSoporte);
            case VENCIDA -> esEscrituraNoExenta(peticion.getMethod(), ruta) ? new SuscripcionVencidaException() : null;
            default -> null;
        };
    }

    private static boolean esEscrituraNoExenta(String metodo, String ruta) {
        return METODOS_DE_ESCRITURA.contains(metodo) && !ruta.startsWith(PREFIJO_SUSCRIPCION);
    }
}
