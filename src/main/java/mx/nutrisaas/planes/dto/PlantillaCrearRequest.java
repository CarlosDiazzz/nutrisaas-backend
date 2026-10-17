package mx.nutrisaas.planes.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PlantillaCrearRequest(
        @Schema(example = "Plan hipocalórico 1,600 kcal") @NotBlank(message = "El nombre es obligatorio")
                @Size(max = 120, message = "El nombre puede tener hasta 120 caracteres")
                String nombre) {}
