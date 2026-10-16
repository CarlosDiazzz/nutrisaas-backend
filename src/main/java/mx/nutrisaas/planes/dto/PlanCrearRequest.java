package mx.nutrisaas.planes.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Crea un borrador con el requerimiento calculado desde la medición del paciente")
public record PlanCrearRequest(
        @Schema(example = "Plan febrero 2027") @NotBlank(message = "El nombre es obligatorio")
                @Size(max = 120, message = "El nombre puede tener hasta 120 caracteres")
                String nombre,
        @Schema(description = "Consulta cuya medición se usa; sin ella, la más reciente") Long consultaId,
        @Schema(description = "Plantilla de la que copiar distribución y menú (disponible en la sección de plantillas)") Long plantillaId) {}
