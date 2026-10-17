package mx.nutrisaas.catalogo.service;

import java.util.List;
import mx.nutrisaas.catalogo.domain.FuenteAlimento;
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
     * Alimento visible para el consultorio del usuario: global o propio. Uno de otro consultorio responde 404.
     * Incluye alimentos desactivados, porque un menú que ya los usa debe poder mostrarlos.
     */
    AlimentoResponse obtenerAlimento(Long id);

    /**
     * Alimentos activos del catálogo global y del consultorio del usuario. Con {@code texto} busca por similitud (tolera errores de escritura) o por coincidencia
     * del nombre, y ordena por similitud; sin texto, por nombre.
     *
     * @param grupoId filtro por grupo; nulo para no filtrar
     * @param subgrupoId filtro por subgrupo; nulo para no filtrar
     * @param fuente filtro por origen; nulo para todos
     */
    PaginaResponse<AlimentoResponse> buscarAlimentos(
            String texto, Long grupoId, Long subgrupoId, FuenteAlimento fuente, int pagina, int tamano);

    /**
     * Alimentos del catálogo global o del consultorio con esos identificadores, activos o no. Los que no existen o
     * son de otro consultorio no aparecen en el resultado (el menú nunca usa alimentos ajenos).
     */
    java.util.Map<Long, AlimentoResponse> alimentosAccesibles(java.util.Collection<Long> ids);
}
