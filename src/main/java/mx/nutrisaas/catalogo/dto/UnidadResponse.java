package mx.nutrisaas.catalogo.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Unidad de medida de una porción")
public record UnidadResponse(
        @Schema(example = "2") Short id,
        @Schema(example = "taza") String nombre,
        @Schema(example = "tz") String abreviatura) {}
