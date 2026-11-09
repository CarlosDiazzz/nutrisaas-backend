package mx.nutrisaas.shared.exception;

import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/**
 * Error de negocio con un código estable ({@code codigo}) que la interfaz reconoce sin leer el mensaje, por
 * ejemplo {@code SUSCRIPCION_VENCIDA} o {@code LIMITE_PACIENTES}. El filtro de suscripción lo convierte en
 * respuesta con {@link #aProblema()}; en cualquier otro punto lo atiende el manejador global.
 */
public abstract class ErrorConCodigoException extends RuntimeException {

    private static final String URI_PROBLEMAS = "https://nutrisaas.mx/problemas/";

    private final HttpStatus estado;
    private final String codigo;
    private final String titulo;
    private final String tipo;

    protected ErrorConCodigoException(HttpStatus estado, String codigo, String titulo, String tipo, String detalle) {
        super(detalle);
        this.estado = estado;
        this.codigo = codigo;
        this.titulo = titulo;
        this.tipo = tipo;
    }

    public HttpStatus getEstado() {
        return estado;
    }

    public String getCodigo() {
        return codigo;
    }

    /** El {@code ProblemDetail} (RFC 7807) de este error, con la propiedad {@code codigo}. */
    public ProblemDetail aProblema() {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(estado, getMessage());
        problema.setType(URI.create(URI_PROBLEMAS + tipo));
        problema.setTitle(titulo);
        problema.setProperty("codigo", codigo);
        return problema;
    }
}
