package mx.nutrisaas.catalogo.service.impl;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import mx.nutrisaas.catalogo.domain.Alimento;
import mx.nutrisaas.catalogo.domain.FuenteAlimento;
import mx.nutrisaas.catalogo.domain.GrupoAlimento;
import mx.nutrisaas.catalogo.domain.SubgrupoAlimento;
import mx.nutrisaas.catalogo.dto.AlimentoResponse;
import mx.nutrisaas.catalogo.dto.GrupoResponse;
import mx.nutrisaas.catalogo.dto.SubgrupoResponse;
import mx.nutrisaas.catalogo.dto.TiempoComidaResponse;
import mx.nutrisaas.catalogo.dto.UnidadResponse;
import mx.nutrisaas.catalogo.mapper.CatalogoMapper;
import mx.nutrisaas.catalogo.repository.AlimentoRepository;
import mx.nutrisaas.catalogo.repository.GrupoAlimentoRepository;
import mx.nutrisaas.catalogo.repository.SubgrupoAlimentoRepository;
import mx.nutrisaas.catalogo.repository.TiempoComidaRepository;
import mx.nutrisaas.catalogo.repository.UnidadMedidaRepository;
import mx.nutrisaas.catalogo.service.CatalogoService;
import mx.nutrisaas.shared.dto.PaginaResponse;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogoServiceImpl implements CatalogoService {

    private final GrupoAlimentoRepository grupos;
    private final SubgrupoAlimentoRepository subgrupos;
    private final UnidadMedidaRepository unidades;
    private final TiempoComidaRepository tiempos;
    private final AlimentoRepository alimentos;
    private final CatalogoReferencias referencias;
    private final CatalogoMapper mapper;

    public CatalogoServiceImpl(
            GrupoAlimentoRepository grupos,
            SubgrupoAlimentoRepository subgrupos,
            UnidadMedidaRepository unidades,
            TiempoComidaRepository tiempos,
            AlimentoRepository alimentos,
            CatalogoReferencias referencias,
            CatalogoMapper mapper) {
        this.grupos = grupos;
        this.subgrupos = subgrupos;
        this.unidades = unidades;
        this.tiempos = tiempos;
        this.alimentos = alimentos;
        this.referencias = referencias;
        this.mapper = mapper;
    }

    @Override
    @Cacheable("catalogo-grupos")
    @Transactional(readOnly = true)
    public List<GrupoResponse> listarGrupos() {
        Map<Short, List<SubgrupoResponse>> subgruposPorGrupo = subgrupos.findAll().stream()
                // Por nombre dentro de cada grupo; los grupos van por su orden (el de los chips).
                .sorted(Comparator.comparing(SubgrupoAlimento::getNombre))
                .collect(Collectors.groupingBy(
                        SubgrupoAlimento::getGrupoId, Collectors.mapping(mapper::aResponse, Collectors.toList())));
        return grupos.findAll().stream()
                .sorted(Comparator.comparing(GrupoAlimento::getOrden))
                .map(grupo -> new GrupoResponse(
                        grupo.getId(), grupo.getNombre(), grupo.getOrden(), subgruposPorGrupo.getOrDefault(grupo.getId(), List.of())))
                .toList();
    }

    @Override
    @Cacheable("catalogo-unidades")
    @Transactional(readOnly = true)
    public List<UnidadResponse> listarUnidades() {
        return unidades.findAll().stream().map(mapper::aResponse).toList();
    }

    @Override
    @Cacheable("catalogo-tiempos-comida")
    @Transactional(readOnly = true)
    public List<TiempoComidaResponse> listarTiemposComida() {
        return tiempos.findAllByOrderByOrdenAsc().stream().map(mapper::aResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AlimentoResponse obtenerAlimento(Long id) {
        Alimento alimento = alimentos
                .buscarAccesible(id, TenantContext.consultorioIdActual())
                .orElseThrow(() -> new RecursoNoEncontradoException("Alimento no encontrado."));
        return aResponse(alimento, referencias.subgruposPorId(), referencias.unidadesPorId(), referencias.nombresDeGrupo());
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Map<Long, AlimentoResponse> alimentosAccesibles(java.util.Collection<Long> ids) {
        if (ids.isEmpty()) {
            return java.util.Map.of();
        }
        Long consultorioId = TenantContext.consultorioIdActual();
        Map<Short, SubgrupoResponse> subgruposPorId = referencias.subgruposPorId();
        Map<Short, UnidadResponse> unidadesPorId = referencias.unidadesPorId();
        Map<Short, String> nombresDeGrupo = referencias.nombresDeGrupo();
        return alimentos.findAllById(ids).stream()
                .filter(alimento -> alimento.esGlobal() || consultorioId.equals(alimento.getConsultorioId()))
                .collect(Collectors.toMap(
                        Alimento::getId, alimento -> aResponse(alimento, subgruposPorId, unidadesPorId, nombresDeGrupo)));
    }

    @Override
    @Transactional(readOnly = true)
    public PaginaResponse<AlimentoResponse> buscarAlimentos(
            String texto, Long grupoId, Long subgrupoId, FuenteAlimento fuente, int pagina, int tamano) {
        String limpio = texto == null ? "" : texto.trim().toLowerCase(Locale.ROOT);
        var resultado = alimentos.buscar(
                escaparComodines(limpio),
                limpio,
                grupoId == null ? AlimentoRepository.SIN_FILTRO : grupoId,
                subgrupoId == null ? AlimentoRepository.SIN_FILTRO : subgrupoId,
                TenantContext.consultorioIdActual(),
                fuente == null ? AlimentoRepository.TODAS_LAS_FUENTES : fuente.name(),
                PageRequest.of(pagina, tamano));

        Map<Short, SubgrupoResponse> subgruposPorId = referencias.subgruposPorId();
        Map<Short, UnidadResponse> unidadesPorId = referencias.unidadesPorId();
        Map<Short, String> nombresDeGrupo = referencias.nombresDeGrupo();
        return PaginaResponse.de(
                resultado, alimento -> aResponse(alimento, subgruposPorId, unidadesPorId, nombresDeGrupo));
    }

    private AlimentoResponse aResponse(
            Alimento alimento,
            Map<Short, SubgrupoResponse> subgruposPorId,
            Map<Short, UnidadResponse> unidadesPorId,
            Map<Short, String> nombresDeGrupo) {
        SubgrupoResponse subgrupo = subgruposPorId.get(alimento.getSubgrupoId());
        return mapper.aResponse(
                alimento, subgrupo, unidadesPorId.get(alimento.getUnidadId()), nombresDeGrupo.get(subgrupo.grupoId()));
    }

    // % y _ son comodines de LIKE: se escapan para que el usuario los busque como texto.
    private static String escaparComodines(String texto) {
        return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
