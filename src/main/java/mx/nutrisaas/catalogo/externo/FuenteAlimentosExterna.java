package mx.nutrisaas.catalogo.externo;

import java.util.Optional;
import mx.nutrisaas.catalogo.domain.FuenteAlimento;
import mx.nutrisaas.shared.exception.ServicioExternoNoDisponibleException;

/**
 * Puerto hacia una base de datos abierta de alimentos. Los adaptadores ocultan el protocolo y los límites de
 * cada fuente. Si la fuente no responde, alcanza su límite o está caída, lanzan
 * {@link ServicioExternoNoDisponibleException}.
 */
public interface FuenteAlimentosExterna {

    /** Fuente que representa este adaptador. */
    FuenteAlimento fuente();

    /** {@code false} si falta la llave o el contacto que exige la fuente; no rompe el arranque. */
    boolean estaConfigurada();

    /** {@code true} si se puede buscar por texto; Open Food Facts solo se consulta por código de barras. */
    boolean admiteBusquedaPorTexto();

    /** Texto de atribución que exige la licencia de la fuente. */
    String atribucion();

    /**
     * @param pagina página a pedir, empezando en 0
     * @throws UnsupportedOperationException si la fuente no admite búsqueda por texto
     */
    PaginaExterna buscar(String texto, int pagina);

    /** Un alimento por su identificador en la fuente; vacío si no existe. */
    Optional<AlimentoExterno> obtener(String idExterno);
}
