package mx.nutrisaas.catalogo.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import mx.nutrisaas.catalogo.domain.Alimento;
import mx.nutrisaas.catalogo.domain.FuenteAlimento;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AlimentoRepository extends JpaRepository<Alimento, Long> {

    /** Sin filtro de grupo ni de subgrupo (los identificadores reales son mayores a 0). */
    long SIN_FILTRO = 0L;

    /** Sin filtro de fuente. */
    String TODAS_LAS_FUENTES = "";

    /**
     * Alimento visible para el consultorio: del catálogo global o propio del consultorio. Uno de otro
     * consultorio no existe para quien lo pide.
     */
    @Query("select a from Alimento a where a.id = :id and (a.consultorioId is null or a.consultorioId = :consultorioId)")
    Optional<Alimento> buscarAccesible(@Param("id") Long id, @Param("consultorioId") Long consultorioId);

    /** El alimento que el consultorio ya importó de esa fuente externa (activo o no). */
    Optional<Alimento> findByConsultorioIdAndFuenteAndFuenteId(Long consultorioId, FuenteAlimento fuente, String fuenteId);

    /** Alimento que pertenece al consultorio (los globales no entran: no se pueden editar). */
    Optional<Alimento> findByIdAndConsultorioId(Long id, Long consultorioId);

    /** Identificadores externos que el consultorio ya importó, para marcarlos en los resultados de búsqueda. */
    @Query("select a.fuenteId from Alimento a where a.consultorioId = :consultorioId and a.fuente = :fuente "
            + "and a.activo = true and a.fuenteId in :fuenteIds")
    List<String> fuenteIdsImportados(
            @Param("consultorioId") Long consultorioId,
            @Param("fuente") FuenteAlimento fuente,
            @Param("fuenteIds") Collection<String> fuenteIds);

    /** {@code true} si algún menú usa el alimento; entonces no se borra, solo se desactiva. */
    @Query(value = "SELECT EXISTS (SELECT 1 FROM menu_alimentos WHERE alimento_id = :id)", nativeQuery = true)
    boolean estaEnAlgunMenu(@Param("id") Long id);

    /**
     * Alimentos activos visibles para el consultorio (globales más los suyos) con filtros opcionales y búsqueda por similitud.
     *
     * <p>Con texto, coincide por similitud de trigramas ({@code %}: tolera errores de escritura) o porque el
     * nombre contiene el texto; ambas condiciones usan el índice {@code ix_alimentos_nombre_trgm}. Se ordena
     * por similitud descendente. Sin texto, por nombre.
     *
     * @param texto texto en minúsculas con los comodines de LIKE ya escapados; vacío para no buscar
     * @param textoSinEscapar el mismo texto sin escapar, para calcular la similitud
     * @param fuente código de la fuente (SMAE, USDA_FDC…); vacío para todas
     */
    @Query(
            value = """
                    SELECT a.*
                    FROM alimentos a
                    JOIN subgrupos_alimento s ON s.id = a.subgrupo_id
                    WHERE a.activo
                      AND (a.consultorio_id IS NULL OR a.consultorio_id = :consultorioId)
                      AND (:fuente = '' OR a.fuente = :fuente)
                      AND (:subgrupoId = 0 OR a.subgrupo_id = :subgrupoId)
                      AND (:grupoId = 0 OR s.grupo_id = :grupoId)
                      AND (:textoSinEscapar = ''
                           OR lower(a.nombre) % :textoSinEscapar
                           OR lower(a.nombre) LIKE '%' || :texto || '%' ESCAPE '\\')
                    ORDER BY CASE WHEN :textoSinEscapar = '' THEN 0
                                  ELSE similarity(lower(a.nombre), :textoSinEscapar) END DESC,
                             a.nombre, a.id
                    """,
            countQuery = """
                    SELECT count(*)
                    FROM alimentos a
                    JOIN subgrupos_alimento s ON s.id = a.subgrupo_id
                    WHERE a.activo
                      AND (a.consultorio_id IS NULL OR a.consultorio_id = :consultorioId)
                      AND (:fuente = '' OR a.fuente = :fuente)
                      AND (:subgrupoId = 0 OR a.subgrupo_id = :subgrupoId)
                      AND (:grupoId = 0 OR s.grupo_id = :grupoId)
                      AND (:textoSinEscapar = ''
                           OR lower(a.nombre) % :textoSinEscapar
                           OR lower(a.nombre) LIKE '%' || :texto || '%' ESCAPE '\\')
                    """,
            nativeQuery = true)
    Page<Alimento> buscar(
            @Param("texto") String texto,
            @Param("textoSinEscapar") String textoSinEscapar,
            @Param("grupoId") long grupoId,
            @Param("subgrupoId") long subgrupoId,
            @Param("consultorioId") long consultorioId,
            @Param("fuente") String fuente,
            Pageable pagina);
}
