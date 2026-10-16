package mx.nutrisaas.catalogo.service;

import java.util.List;
import mx.nutrisaas.catalogo.dto.AlimentoResponse;
import mx.nutrisaas.catalogo.dto.GrupoResponse;
import mx.nutrisaas.catalogo.dto.TiempoComidaResponse;
import mx.nutrisaas.catalogo.dto.UnidadResponse;
import mx.nutrisaas.shared.dto.PaginaResponse;

/** Catálogo SMAE: global (sin consultorio) y de solo lectura. */
public interface CatalogoService {

    /** Grupos en orden, cada uno con sus subgrupos y el aporte por equivalente. */
    List<GrupoResponse> listarGrupos();

    List<UnidadResponse> listarUnidades();

    /** Tiempos de comida en el orden del día. */
    List<TiempoComidaResponse> listarTiemposComida();

    /**
     * Alimentos activos. Con {@code texto} busca por similitud (tolera errores de escritura) o por coincidencia
     * del nombre, y ordena por similitud; sin texto, por nombre.
     *
     * @param grupoId filtro por grupo; nulo para no filtrar
     * @param subgrupoId filtro por subgrupo; nulo para no filtrar
     */
    PaginaResponse<AlimentoResponse> buscarAlimentos(
            String texto, Long grupoId, Long subgrupoId, int pagina, int tamano);
}
