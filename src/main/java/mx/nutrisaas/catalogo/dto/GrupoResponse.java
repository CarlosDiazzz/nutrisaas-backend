package mx.nutrisaas.catalogo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Grupo de alimentos con sus subgrupos")
public record GrupoResponse(
        @Schema(example = "3") Short id,
        @Schema(example = "Cereales y tubérculos") String nombre,
        @Schema(example = "3") short orden,
        List<SubgrupoResponse> subgrupos) {}
