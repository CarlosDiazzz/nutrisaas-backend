package mx.nutrisaas.consulta.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

@Schema(description = "Registro de una consulta con su medición. El IMC lo calcula el servidor.")
public record ConsultaRequest(
        @Schema(description = "Cita de origen, opcional. Si se envía, la cita pasa a ATENDIDA en la misma transacción", example = "42") Long citaId,
        @Schema(example = "Seguimiento") @Size(max = 255, message = "El motivo no puede pasar de 255 caracteres") String motivo,
        @Schema(example = "Buena adherencia al plan. Aumentar verduras en la cena.") @Size(max = 4000, message = "Las notas no pueden pasar de 4000 caracteres") String notas,
        @Schema(description = "Peso en kg", example = "68.5") @NotNull(message = "El peso es obligatorio") @DecimalMin(value = "0.01", message = "El peso debe ser mayor a 0") @DecimalMax(value = "499.99", message = "El peso debe ser menor a 500 kg") BigDecimal pesoKg,
        @Schema(description = "Talla en cm", example = "162.0") @NotNull(message = "La talla es obligatoria") @DecimalMin(value = "30.0", message = "La talla debe estar entre 30 y 250 cm") @DecimalMax(value = "250.0", message = "La talla debe estar entre 30 y 250 cm") BigDecimal tallaCm,
        @Schema(description = "Cintura en cm", example = "80.0") @DecimalMin(value = "0.1", message = "La cintura debe ser mayor a 0") @DecimalMax(value = "999.9", message = "La cintura no es válida") BigDecimal cinturaCm,
        @Schema(description = "Cadera en cm", example = "98.0") @DecimalMin(value = "0.1", message = "La cadera debe ser mayor a 0") @DecimalMax(value = "999.9", message = "La cadera no es válida") BigDecimal caderaCm,
        @Schema(description = "Porcentaje de grasa corporal", example = "28.5") @DecimalMin(value = "0.0", message = "El porcentaje de grasa debe estar entre 0 y 100") @DecimalMax(value = "100.0", message = "El porcentaje de grasa debe estar entre 0 y 100") BigDecimal porcentajeGrasa) {}
