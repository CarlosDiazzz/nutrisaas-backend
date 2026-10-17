package mx.nutrisaas.catalogo.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Tiempo de comida")
public record TiempoComidaResponse(
        @Schema(example = "COLACION_MATUTINA") String codigo,
        @Schema(example = "Colación matutina") String nombre,
        @Schema(example = "2") short orden) {}
