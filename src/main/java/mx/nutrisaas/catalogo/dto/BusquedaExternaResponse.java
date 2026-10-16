package mx.nutrisaas.catalogo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Página de resultados de una base de datos abierta")
public record BusquedaExternaResponse(
        List<AlimentoExternoResponse> contenido,
        @Schema(description = "Página actual, desde 0") int pagina,
        long totalElementos,
        int totalPaginas,
        @Schema(description = "Fuente que se debe citar al mostrar los datos", example = "Datos: USDA FoodData Central") String atribucion) {}
