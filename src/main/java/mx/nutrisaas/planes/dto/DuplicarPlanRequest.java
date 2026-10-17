package mx.nutrisaas.planes.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "Copia un plan: como plantilla (`comoPlantilla`) o como borrador de un paciente (`pacienteId`). Solo uno de los dos.")
public record DuplicarPlanRequest(
        @Schema(example = "true") Boolean comoPlantilla,
        @Schema(example = "15") Long pacienteId,
        @Schema(description = "Nombre de la copia; por defecto «<nombre> (copia)»", example = "Plan base de Ana")
                @Size(max = 120, message = "El nombre puede tener hasta 120 caracteres")
                String nombre) {}
