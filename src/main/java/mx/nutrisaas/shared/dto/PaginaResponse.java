package mx.nutrisaas.shared.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/**
 * Página de resultados. {@code pagina} empieza en 0.
 */
@Schema(description = "Página de resultados")
public record PaginaResponse<T>(
        List<T> contenido,
        @Schema(description = "Número de página, empezando en 0", example = "0") int pagina,
        @Schema(description = "Elementos por página", example = "10") int tamano,
        @Schema(description = "Total de elementos", example = "48") long totalElementos,
        @Schema(description = "Total de páginas", example = "5") int totalPaginas) {

    public static <E, T> PaginaResponse<T> de(Page<E> pagina, Function<E, T> conversor) {
        return new PaginaResponse<>(
                pagina.getContent().stream().map(conversor).toList(),
                pagina.getNumber(),
                pagina.getSize(),
                pagina.getTotalElements(),
                pagina.getTotalPages());
    }

    /** Pagina una lista que ya está completa en memoria (listados cuyos filtros se calculan, no se consultan). */
    public static <T> PaginaResponse<T> deLista(List<T> todos, int pagina, int tamano) {
        int desde = (int) Math.min((long) pagina * tamano, todos.size());
        int hasta = Math.min(desde + tamano, todos.size());
        int totalPaginas = (int) Math.ceil(todos.size() / (double) tamano);
        return new PaginaResponse<>(todos.subList(desde, hasta), pagina, tamano, todos.size(), totalPaginas);
    }
}
