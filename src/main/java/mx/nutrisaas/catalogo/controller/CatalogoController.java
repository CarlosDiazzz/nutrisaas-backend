package mx.nutrisaas.catalogo.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import mx.nutrisaas.catalogo.domain.FuenteAlimento;
import mx.nutrisaas.catalogo.dto.AlimentoResponse;
import mx.nutrisaas.catalogo.dto.GrupoResponse;
import mx.nutrisaas.catalogo.dto.TiempoComidaResponse;
import mx.nutrisaas.catalogo.dto.UnidadResponse;
import mx.nutrisaas.catalogo.service.CatalogoService;
import mx.nutrisaas.shared.dto.PaginaResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/catalogo")
@Validated
@PreAuthorize("hasRole('NUTRIOLOGO')")
@Tag(name = "Catálogo SMAE", description = "Alimentos y equivalentes del Sistema Mexicano de Alimentos Equivalentes (solo lectura)")
public class CatalogoController {

    private static final int TAMANO_MAXIMO = 50;

    private final CatalogoService servicio;

    public CatalogoController(CatalogoService servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/grupos")
    @Operation(summary = "Grupos de alimentos con sus subgrupos y el aporte por equivalente")
    public List<GrupoResponse> listarGrupos() {
        return servicio.listarGrupos();
    }

    @GetMapping("/alimentos")
    @Operation(
            summary = "Busca alimentos del catálogo",
            description = "Solo alimentos activos. `q` busca por similitud (tolera errores de escritura: `tortila` "
                    + "encuentra `Tortilla de maíz`) y también por coincidencia del nombre; con `q` se ordena por similitud. "
                    + "Incluye los alimentos del catálogo global y los del consultorio; `fuente` filtra por origen. "
                    + "Paginación desde la página 0, de 20 por defecto.")
    public PaginaResponse<AlimentoResponse> buscarAlimentos(
            @Parameter(description = "Texto a buscar en el nombre", example = "tortila") @RequestParam(name = "q", defaultValue = "") String texto,
            @RequestParam(required = false) Long grupoId,
            @RequestParam(required = false) Long subgrupoId,
            @Parameter(description = "Origen del alimento: SMAE, USDA_FDC, OPEN_FOOD_FACTS o PROPIO") @RequestParam(required = false) FuenteAlimento fuente,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "La página no puede ser negativa") int page,
            @RequestParam(defaultValue = "20")
                    @Min(value = 1, message = "El tamaño debe ser al menos 1")
                    @Max(value = TAMANO_MAXIMO, message = "El tamaño máximo es 50")
                    int size) {
        return servicio.buscarAlimentos(texto, grupoId, subgrupoId, fuente, page, size);
    }

    @GetMapping("/alimentos/{id}")
    @Operation(
            summary = "Consulta un alimento",
            description = "Del catálogo global o del consultorio del usuario; uno de otro consultorio responde 404.")
    public AlimentoResponse obtenerAlimento(@PathVariable Long id) {
        return servicio.obtenerAlimento(id);
    }

    @GetMapping("/unidades")
    @Operation(summary = "Unidades de medida de las porciones")
    public List<UnidadResponse> listarUnidades() {
        return servicio.listarUnidades();
    }

    @GetMapping("/tiempos-comida")
    @Operation(summary = "Tiempos de comida, en el orden del día")
    public List<TiempoComidaResponse> listarTiemposComida() {
        return servicio.listarTiemposComida();
    }
}
