package mx.nutrisaas.catalogo.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import mx.nutrisaas.catalogo.domain.FuenteAlimento;
import mx.nutrisaas.catalogo.dto.AlimentoExternoResponse;
import mx.nutrisaas.catalogo.dto.BusquedaExternaResponse;
import mx.nutrisaas.catalogo.dto.PorcionSugeridaResponse;
import mx.nutrisaas.catalogo.dto.SugerirPorcionRequest;
import mx.nutrisaas.catalogo.service.CatalogoExternoService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/catalogo/externo")
@Validated
@PreAuthorize("hasRole('NUTRIOLOGO')")
@Tag(name = "Bases de alimentos abiertas", description = "USDA FoodData Central y Open Food Facts. El navegador nunca las llama directo")
public class CatalogoExternoController {

    private final CatalogoExternoService servicio;

    public CatalogoExternoController(CatalogoExternoService servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/buscar")
    @Operation(
            summary = "Busca alimentos en una base abierta",
            description = "Solo USDA_FDC admite texto. Respuestas en caché 24 h. Si la fuente falla, alcanza su límite o "
                    + "no está configurada responde 503.")
    public BusquedaExternaResponse buscar(
            @Parameter(description = "Base externa", example = "USDA_FDC") @RequestParam FuenteAlimento fuente,
            @Parameter(description = "Texto a buscar (en inglés para USDA)", example = "apple raw") @RequestParam(name = "q") String texto,
            @RequestParam(name = "page", defaultValue = "0") @Min(value = 0, message = "La página no puede ser negativa") int pagina) {
        return servicio.buscar(fuente, texto, pagina);
    }

    @GetMapping("/producto")
    @Operation(summary = "Consulta un producto de Open Food Facts por código de barras", description = "404 si no existe.")
    public AlimentoExternoResponse obtenerProducto(
            @Parameter(description = "Código de barras de 8 a 14 dígitos", example = "3017620422003") @RequestParam String codigo) {
        return servicio.obtenerProducto(codigo);
    }

    @PostMapping("/sugerir-porcion")
    @Operation(
            summary = "Sugiere los gramos de un equivalente",
            description = "gramos = aporte del subgrupo en su nutriente de referencia ÷ (nutriente por 100 g ÷ 100). "
                    + "Si el nutriente es 0 o falta, no se sugiere.")
    public PorcionSugeridaResponse sugerirPorcion(@Valid @RequestBody SugerirPorcionRequest solicitud) {
        return servicio.sugerirPorcion(solicitud);
    }
}
