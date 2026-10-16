package mx.nutrisaas.catalogo.externo;

import java.util.List;

/**
 * Página de resultados de una fuente externa. {@code pagina} empieza en 0.
 */
public record PaginaExterna(List<AlimentoExterno> resultados, int pagina, long totalElementos, int totalPaginas) {}
