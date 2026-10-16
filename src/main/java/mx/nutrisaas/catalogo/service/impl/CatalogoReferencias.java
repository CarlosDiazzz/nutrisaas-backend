package mx.nutrisaas.catalogo.service.impl;

import java.util.Map;
import java.util.stream.Collectors;
import mx.nutrisaas.catalogo.domain.GrupoAlimento;
import mx.nutrisaas.catalogo.domain.SubgrupoAlimento;
import mx.nutrisaas.catalogo.domain.UnidadMedida;
import mx.nutrisaas.catalogo.dto.SubgrupoResponse;
import mx.nutrisaas.catalogo.dto.UnidadResponse;
import mx.nutrisaas.catalogo.mapper.CatalogoMapper;
import mx.nutrisaas.catalogo.repository.GrupoAlimentoRepository;
import mx.nutrisaas.catalogo.repository.SubgrupoAlimentoRepository;
import mx.nutrisaas.catalogo.repository.UnidadMedidaRepository;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Catálogos pequeños indexados por id, en caché: no cambian en tiempo de ejecución. Es un componente aparte
 * porque {@code @Cacheable} no funciona al llamar a un método de la misma clase.
 */
@Component
public class CatalogoReferencias {

    private final GrupoAlimentoRepository grupos;
    private final SubgrupoAlimentoRepository subgrupos;
    private final UnidadMedidaRepository unidades;
    private final CatalogoMapper mapper;

    public CatalogoReferencias(
            GrupoAlimentoRepository grupos,
            SubgrupoAlimentoRepository subgrupos,
            UnidadMedidaRepository unidades,
            CatalogoMapper mapper) {
        this.grupos = grupos;
        this.subgrupos = subgrupos;
        this.unidades = unidades;
        this.mapper = mapper;
    }

    @Cacheable("catalogo-subgrupos-por-id")
    @Transactional(readOnly = true)
    public Map<Short, SubgrupoResponse> subgruposPorId() {
        return subgrupos.findAll().stream()
                .collect(Collectors.toUnmodifiableMap(SubgrupoAlimento::getId, mapper::aResponse));
    }

    @Cacheable("catalogo-unidades-por-id")
    @Transactional(readOnly = true)
    public Map<Short, UnidadResponse> unidadesPorId() {
        return unidades.findAll().stream()
                .collect(Collectors.toUnmodifiableMap(UnidadMedida::getId, mapper::aResponse));
    }

    @Cacheable("catalogo-nombres-de-grupo")
    @Transactional(readOnly = true)
    public Map<Short, String> nombresDeGrupo() {
        return grupos.findAll().stream()
                .collect(Collectors.toUnmodifiableMap(GrupoAlimento::getId, GrupoAlimento::getNombre, (a, b) -> a));
    }

}
