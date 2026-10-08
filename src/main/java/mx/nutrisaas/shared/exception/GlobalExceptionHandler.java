package mx.nutrisaas.shared.exception;

import java.net.URI;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Traduce excepciones a {@link ProblemDetail} (RFC 7807). Los controladores
 * no arman respuestas de error por su cuenta.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static final String MENSAJE_ERROR_INESPERADO =
            "Ocurrió un error inesperado. Intenta de nuevo más tarde.";
    private static final String MENSAJE_ACCESO_DENEGADO =
            "No tienes permiso para realizar esta operación.";
    private static final String MENSAJE_VALIDACION = "Los datos enviados no son válidos.";

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        List<CampoInvalido> errores = ex.getBindingResult().getFieldErrors().stream()
                .map(GlobalExceptionHandler::aCampoInvalido)
                .toList();
        ProblemDetail problema = crearProblema(
                HttpStatus.BAD_REQUEST, "Datos inválidos", MENSAJE_VALIDACION, "datos-invalidos");
        problema.setProperty("errores", errores);
        return ResponseEntity.badRequest().body(problema);
    }

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ProblemDetail manejarNoEncontrado(RecursoNoEncontradoException ex) {
        return crearProblema(
                HttpStatus.NOT_FOUND, "Recurso no encontrado", ex.getMessage(), "no-encontrado");
    }

    @ExceptionHandler(ReglaDeNegocioException.class)
    public ProblemDetail manejarReglaDeNegocio(ReglaDeNegocioException ex) {
        return crearProblema(
                HttpStatus.UNPROCESSABLE_ENTITY, "Regla de negocio", ex.getMessage(), "regla-de-negocio");
    }

    @ExceptionHandler({AccesoDenegadoException.class, AccessDeniedException.class})
    public ProblemDetail manejarAccesoDenegado(RuntimeException ex) {
        return crearProblema(
                HttpStatus.FORBIDDEN, "Acceso denegado", MENSAJE_ACCESO_DENEGADO, "acceso-denegado");
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail manejarErrorInesperado(Exception ex) {
        // La traza queda solo en el log del servidor; el cliente recibe un mensaje genérico.
        log.error("Error inesperado al procesar la petición", ex);
        return crearProblema(
                HttpStatus.INTERNAL_SERVER_ERROR, "Error interno", MENSAJE_ERROR_INESPERADO, "error-interno");
    }

    private static ProblemDetail crearProblema(HttpStatus estado, String titulo, String detalle, String tipo) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(estado, detalle);
        problema.setTitle(titulo);
        problema.setType(URI.create("https://nutrisaas.mx/errores/" + tipo));
        return problema;
    }

    private static CampoInvalido aCampoInvalido(FieldError error) {
        return new CampoInvalido(error.getField(), error.getDefaultMessage());
    }

    /** Detalle de un campo que no pasó la validación. */
    public record CampoInvalido(String campo, String mensaje) {}
}
