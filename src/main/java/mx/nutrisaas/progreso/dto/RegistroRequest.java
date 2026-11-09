package mx.nutrisaas.progreso.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

@Schema(description = "Peso y medidas del día que registra el paciente")
public record RegistroRequest(
        @Schema(example = "67.3")
                @NotNull(message = "El peso es obligatorio")
                @DecimalMin(value = "0.0", inclusive = false, message = "El peso debe ser mayor a 0")
                @DecimalMax(value = "500.0", inclusive = false, message = "El peso debe ser menor a 500 kg")
                BigDecimal pesoKg,
        @Schema(example = "78.0")
                @DecimalMin(value = "0.0", inclusive = false, message = "La cintura debe ser mayor a 0")
                @DecimalMax(value = "300.0", message = "La cintura no puede pasar de 300 cm")
                BigDecimal cinturaCm,
        @Schema(example = "Después de caminar") @Size(max = 255, message = "Las notas no pueden pasar de 255 caracteres") String notas) {}
