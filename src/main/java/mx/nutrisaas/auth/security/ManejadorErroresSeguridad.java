package mx.nutrisaas.auth.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

/** Responde 401 y 403 de la cadena de seguridad con el mismo formato {@code ProblemDetail} del resto de la API. */
public class ManejadorErroresSeguridad implements AuthenticationEntryPoint, AccessDeniedHandler {

    private static final String URI_ERRORES = "https://nutrisaas.mx/errores/";

    private final ObjectMapper mapeadorJson;

    public ManejadorErroresSeguridad(ObjectMapper mapeadorJson) {
        this.mapeadorJson = mapeadorJson;
    }

    @Override
    public void commence(HttpServletRequest peticion, HttpServletResponse respuesta, AuthenticationException ex)
            throws IOException {
        escribir(respuesta, HttpStatus.UNAUTHORIZED, "No autenticado", "Inicia sesión para continuar.", "no-autenticado");
    }

    @Override
    public void handle(HttpServletRequest peticion, HttpServletResponse respuesta, AccessDeniedException ex)
            throws IOException {
        escribir(
                respuesta,
                HttpStatus.FORBIDDEN,
                "Acceso denegado",
                "No tienes permiso para realizar esta operación.",
                "acceso-denegado");
    }

    private void escribir(HttpServletResponse respuesta, HttpStatus estado, String titulo, String detalle, String tipo)
            throws IOException {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(estado, detalle);
        problema.setTitle(titulo);
        problema.setType(URI.create(URI_ERRORES + tipo));
        respuesta.setStatus(estado.value());
        respuesta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        mapeadorJson.writeValue(respuesta.getOutputStream(), problema);
    }
}
