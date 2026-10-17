package mx.nutrisaas.paciente.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import mx.nutrisaas.paciente.domain.TipoAlergia;

@Schema(description = "Alergia o intolerancia a registrar")
public record AlergiaRequest(
        @Schema(example = "Lactosa") @NotBlank(message = "La sustancia es obligatoria") @Size(max = 100, message = "La sustancia no puede pasar de 100 caracteres") String sustancia,
        @Schema(example = "INTOLERANCIA") @NotNull(message = "El tipo es obligatorio") TipoAlergia tipo,
        @Schema(example = "Malestar digestivo con lácteos") @Size(max = 255, message = "Las observaciones no pueden pasar de 255 caracteres") String observaciones) {}
