package mx.nutrisaas.catalogo.service.impl;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import mx.nutrisaas.calculos.dominio.AporteNutricional;
import mx.nutrisaas.calculos.dominio.CalculadoraPorcionEquivalente;
import mx.nutrisaas.calculos.dominio.NutrienteReferencia;
import mx.nutrisaas.calculos.dominio.ResultadoPorcion;
import mx.nutrisaas.catalogo.domain.FuenteAlimento;
import mx.nutrisaas.catalogo.dto.AlimentoExternoResponse;
import mx.nutrisaas.catalogo.dto.BusquedaExternaResponse;
import mx.nutrisaas.catalogo.dto.PorcionSugeridaResponse;
import mx.nutrisaas.catalogo.dto.PorcionSugeridaResponse.AporteResponse;
import mx.nutrisaas.catalogo.dto.SubgrupoResponse;
import mx.nutrisaas.catalogo.dto.SugerirPorcionRequest;
import mx.nutrisaas.catalogo.externo.AlimentoExterno;
import mx.nutrisaas.catalogo.externo.BuscadorExterno;
import mx.nutrisaas.catalogo.externo.FuenteAlimentosExterna;
import mx.nutrisaas.catalogo.externo.PaginaExterna;
import mx.nutrisaas.catalogo.repository.AlimentoRepository;
import mx.nutrisaas.catalogo.service.CatalogoExternoService;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.exception.ReglaDeNegocioException;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogoExternoServiceImpl implements CatalogoExternoService {

    static final int LARGO_MINIMO_DE_BUSQUEDA = 2;
    static final int LARGO_MAXIMO_DE_BUSQUEDA = 100;
    private static final Pattern CODIGO_DE_BARRAS = Pattern.compile("\\d{8,14}");
    private static final Pattern ESPACIOS = Pattern.compile("\\s+");
    private static final String AVISO_DESVIACION =
            "Este alimento se aleja del promedio del subgrupo; revisa el subgrupo elegido.";
    private static final String AVISO_SIN_SUGERENCIA =
            "No hay datos suficientes para sugerir los gramos; captúralos según el SMAE.";

    private final BuscadorExterno buscador;
    private final AlimentoRepository alimentos;
    private final CatalogoReferencias referencias;

    public CatalogoExternoServiceImpl(BuscadorExterno buscador, AlimentoRepository alimentos, CatalogoReferencias referencias) {
        this.buscador = buscador;
        this.alimentos = alimentos;
        this.referencias = referencias;
    }

    @Override
    @Transactional(readOnly = true)
    public BusquedaExternaResponse buscar(FuenteAlimento fuente, String texto, int pagina) {
        FuenteAlimentosExterna adaptador = fuenteExterna(fuente);
        if (!adaptador.admiteBusquedaPorTexto()) {
            throw new ReglaDeNegocioException("Esa fuente solo se consulta por código de barras.");
        }
        String normalizado = normalizar(texto);
        if (normalizado.length() < LARGO_MINIMO_DE_BUSQUEDA || normalizado.length() > LARGO_MAXIMO_DE_BUSQUEDA) {
            throw new ReglaDeNegocioException("Escribe entre 2 y 100 caracteres para buscar.");
        }
        buscador.fuenteConfigurada(fuente);

        PaginaExterna resultado = buscador.buscar(fuente, normalizado, pagina);
        Set<String> importados = idsYaImportados(fuente, resultado.resultados());
        List<AlimentoExternoResponse> contenido = resultado.resultados().stream()
                .map(alimento -> aResponse(alimento, importados.contains(alimento.idExterno())))
                .toList();
        return new BusquedaExternaResponse(
                contenido, resultado.pagina(), resultado.totalElementos(), resultado.totalPaginas(), adaptador.atribucion());
    }

    @Override
    @Transactional(readOnly = true)
    public AlimentoExternoResponse obtenerProducto(String codigoDeBarras) {
        String codigo = codigoDeBarras == null ? "" : codigoDeBarras.trim();
        if (!CODIGO_DE_BARRAS.matcher(codigo).matches()) {
            throw new ReglaDeNegocioException("El código de barras debe tener entre 8 y 14 dígitos.");
        }
        buscador.fuenteConfigurada(FuenteAlimento.OPEN_FOOD_FACTS);

        AlimentoExterno producto = buscador.obtener(FuenteAlimento.OPEN_FOOD_FACTS, codigo);
        if (producto == null) {
            throw new RecursoNoEncontradoException("No encontramos ese producto en Open Food Facts.");
        }
        boolean yaImportado = !alimentos
                .fuenteIdsImportados(TenantContext.consultorioIdActual(), FuenteAlimento.OPEN_FOOD_FACTS, List.of(codigo))
                .isEmpty();
        return aResponse(producto, yaImportado);
    }

    @Override
    public PorcionSugeridaResponse sugerirPorcion(SugerirPorcionRequest solicitud) {
        SubgrupoResponse subgrupo = referencias.subgruposPorId().get(solicitud.subgrupoId());
        if (subgrupo == null) {
            throw new ReglaDeNegocioException("El subgrupo elegido no existe.");
        }
        String grupo = referencias.nombresDeGrupo().get(subgrupo.grupoId());
        NutrienteReferencia referencia = CalculadoraPorcionEquivalente.nutrienteDeReferencia(grupo)
                .orElseThrow(() -> new ReglaDeNegocioException("El grupo del subgrupo no tiene nutriente de referencia."));
        AporteNutricional delSubgrupo = new AporteNutricional(
                subgrupo.energiaKcal(), subgrupo.proteinaG(), subgrupo.lipidosG(), subgrupo.hidratosG());
        AporteNutricional por100g = new AporteNutricional(
                solicitud.energiaKcal100g(), solicitud.proteinaG100g(), solicitud.lipidosG100g(), solicitud.hidratosG100g());

        BigDecimal sugeridos = CalculadoraPorcionEquivalente.gramosPorEquivalente(delSubgrupo, por100g, referencia)
                .orElse(null);
        BigDecimal aEvaluar = solicitud.gramos() != null ? solicitud.gramos() : sugeridos;
        if (aEvaluar == null) {
            return new PorcionSugeridaResponse(null, referencia.etiqueta(), null, null, false, AVISO_SIN_SUGERENCIA);
        }
        ResultadoPorcion resultado = CalculadoraPorcionEquivalente.evaluar(delSubgrupo, por100g, aEvaluar);
        AporteNutricional aporte = resultado.aporte();
        return new PorcionSugeridaResponse(
                sugeridos,
                referencia.etiqueta(),
                new AporteResponse(aporte.energiaKcal(), aporte.proteinaG(), aporte.lipidosG(), aporte.hidratosG()),
                resultado.desviacionEnergiaPct(),
                resultado.seAlejaDelPromedio(),
                resultado.seAlejaDelPromedio() ? AVISO_DESVIACION : null);
    }

    private FuenteAlimentosExterna fuenteExterna(FuenteAlimento fuente) {
        if (fuente == null || !fuente.esImportado()) {
            throw new ReglaDeNegocioException("Elige una base externa: USDA_FDC u OPEN_FOOD_FACTS.");
        }
        return buscador.fuente(fuente);
    }

    private Set<String> idsYaImportados(FuenteAlimento fuente, List<AlimentoExterno> resultados) {
        if (resultados.isEmpty()) {
            return Set.of();
        }
        List<String> ids = resultados.stream().map(AlimentoExterno::idExterno).toList();
        return Set.copyOf(alimentos.fuenteIdsImportados(TenantContext.consultorioIdActual(), fuente, ids));
    }

    private static String normalizar(String texto) {
        return texto == null ? "" : ESPACIOS.matcher(texto.trim()).replaceAll(" ").toLowerCase(Locale.ROOT);
    }

    private static AlimentoExternoResponse aResponse(AlimentoExterno alimento, boolean yaImportado) {
        return new AlimentoExternoResponse(
                alimento.fuente(),
                alimento.idExterno(),
                alimento.nombre(),
                alimento.marca(),
                alimento.energiaKcal100g(),
                alimento.proteinaG100g(),
                alimento.lipidosG100g(),
                alimento.hidratosG100g(),
                yaImportado);
    }
}
