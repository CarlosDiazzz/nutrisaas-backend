package mx.nutrisaas.shared.exception;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import java.net.URI;
import java.sql.SQLException;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.dao.DataIntegrityViolationException;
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

    // SQLSTATE de PostgreSQL para violaciones de integridad.
    private static final String SQLSTATE_DUPLICADO = "23505";
    private static final String SQLSTATE_EMPALME = "23P01";
    private static final String SQLSTATE_LLAVE_FORANEA = "23503";
    private static final String SQLSTATE_CHECK = "23514";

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

    @ExceptionHandler(ConstraintViolationException.class)
    public ProblemDetail manejarViolacionesDeRestriccion(ConstraintViolationException ex) {
        List<CampoInvalido> errores = ex.getConstraintViolations().stream()
                .map(violacion -> new CampoInvalido(nombreDelCampo(violacion.getPropertyPath()), violacion.getMessage()))
                .toList();
        ProblemDetail problema = crearProblema(
                HttpStatus.BAD_REQUEST, "Datos inválidos", MENSAJE_VALIDACION, "datos-invalidos");
        problema.setProperty("errores", errores);
        return problema;
    }

    @ExceptionHandler(NoAutenticadoException.class)
    public ProblemDetail manejarNoAutenticado(NoAutenticadoException ex) {
        return crearProblema(HttpStatus.UNAUTHORIZED, "No autenticado", ex.getMessage(), "no-autenticado");
    }

    @ExceptionHandler(ConflictoException.class)
    public ProblemDetail manejarConflicto(ConflictoException ex) {
        return crearProblema(HttpStatus.CONFLICT, "Conflicto", ex.getMessage(), "conflicto");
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

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail manejarIntegridadDeDatos(DataIntegrityViolationException ex) {
        SQLException causa = buscarSqlException(ex);
        String sqlState = causa == null ? null : causa.getSQLState();
        // La restricción se registra para diagnosticar, pero nunca llega al cliente. No se registra la
        // excepción completa: el mensaje de PostgreSQL incluye los valores del renglón (datos personales).
        log.warn("Violación de integridad en la base de datos (SQLSTATE {}, restricción {})",
                sqlState, nombreDeLaRestriccion(causa));
        if (SQLSTATE_DUPLICADO.equals(sqlState)) {
            return crearProblema(HttpStatus.CONFLICT, "Registro duplicado", "El registro ya existe.", "registro-duplicado");
        }
        if (SQLSTATE_EMPALME.equals(sqlState)) {
            return crearProblema(
                    HttpStatus.CONFLICT, "Horario empalmado", "El horario se empalma con otro registro.", "horario-empalmado");
        }
        if (SQLSTATE_LLAVE_FORANEA.equals(sqlState)) {
            return crearProblema(
                    HttpStatus.CONFLICT,
                    "Referencia inválida",
                    "La operación hace referencia a datos inexistentes o en uso.",
                    "referencia-invalida");
        }
        if (SQLSTATE_CHECK.equals(sqlState)) {
            return crearProblema(
                    HttpStatus.BAD_REQUEST,
                    "Datos inválidos",
                    "Algún dato no cumple las reglas de validación.",
                    "datos-invalidos");
        }
        return manejarErrorInesperado(ex);
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail manejarErrorInesperado(Exception ex) {
        // La traza queda solo en el log del servidor; el cliente recibe un mensaje genérico.
        log.error("Error inesperado al procesar la petición", ex);
        return crearProblema(
                HttpStatus.INTERNAL_SERVER_ERROR, "Error interno", MENSAJE_ERROR_INESPERADO, "error-interno");
    }

    private static String nombreDelCampo(Path ruta) {
        String completa = ruta.toString();
        return completa.substring(completa.indexOf('.') + 1);
    }

    private static final Pattern RESTRICCION = Pattern.compile("constraint \"([^\"]+)\"");

    private static String nombreDeLaRestriccion(SQLException causa) {
        if (causa == null || causa.getMessage() == null) {
            return "desconocida";
        }
        Matcher coincidencia = RESTRICCION.matcher(causa.getMessage());
        return coincidencia.find() ? coincidencia.group(1) : "desconocida";
    }

    private static SQLException buscarSqlException(Throwable ex) {
        for (Throwable actual = ex; actual != null; actual = actual.getCause()) {
            if (actual instanceof SQLException sql) {
                return sql;
            }
        }
        return null;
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
