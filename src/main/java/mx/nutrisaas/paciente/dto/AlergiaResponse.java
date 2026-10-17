package mx.nutrisaas.paciente.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import mx.nutrisaas.paciente.domain.TipoAlergia;

@Schema(description = "Alergia o intolerancia de un paciente")
public record AlergiaResponse(
        @Schema(example = "3") Long id,
        @Schema(example = "Lactosa") String sustancia,
        @Schema(example = "INTOLERANCIA") TipoAlergia tipo,
        @Schema(example = "Malestar digestivo con lácteos") String observaciones) {}
