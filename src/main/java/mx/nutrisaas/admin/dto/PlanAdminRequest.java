package mx.nutrisaas.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

@Schema(description = "Plan del catálogo. Cambiar el precio no afecta a los periodos ya creados.")
public record PlanAdminRequest(
        @Schema(example = "Equipo") @NotBlank(message = "El nombre es obligatorio") @Size(max = 60, message = "El nombre no puede pasar de 60 caracteres") String nombre,
        @Schema(example = "649.00") @NotNull(message = "El precio es obligatorio") @DecimalMin(value = "0.00", message = "El precio no puede ser negativo") BigDecimal precioMensual,
        @Schema(description = "Vacío = ilimitado", example = "300") @Min(value = 1, message = "El máximo de pacientes debe ser al menos 1") Integer maxPacientes,
        @Schema(description = "Vacío = ilimitado", example = "5") @Min(value = 1, message = "El máximo de nutriólogos debe ser al menos 1") Integer maxNutriologos,
        @Schema(description = "Solo al editar; al crear el plan queda activo") Boolean activo) {}
