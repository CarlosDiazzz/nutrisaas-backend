package mx.nutrisaas.catalogo.service;

import mx.nutrisaas.catalogo.domain.FuenteAlimento;
import mx.nutrisaas.catalogo.dto.AlimentoExternoResponse;
import mx.nutrisaas.catalogo.dto.BusquedaExternaResponse;
import mx.nutrisaas.catalogo.dto.PorcionSugeridaResponse;
import mx.nutrisaas.catalogo.dto.SugerirPorcionRequest;

/** Consulta de bases de datos abiertas y cálculo de la porción equivalente. No guarda nada. */
public interface CatalogoExternoService {

    /**
     * Busca por texto en una fuente que lo admita (USDA). Las respuestas se cachean 24 h.
     *
     * @param pagina página desde 0
     * @throws mx.nutrisaas.shared.exception.ServicioExternoNoDisponibleException si la fuente falla, alcanzó su
     *     límite o no está configurada
     */
    BusquedaExternaResponse buscar(FuenteAlimento fuente, String texto, int pagina);

    /** Un producto de Open Food Facts por código de barras; 404 si no existe. */
    AlimentoExternoResponse obtenerProducto(String codigoDeBarras);

    /** Gramos de un equivalente del subgrupo y desviación de energía contra su promedio. */
    PorcionSugeridaResponse sugerirPorcion(SugerirPorcionRequest solicitud);
}
