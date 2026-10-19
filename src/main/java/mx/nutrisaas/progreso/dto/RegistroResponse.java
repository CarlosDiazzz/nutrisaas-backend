package mx.nutrisaas.progreso.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(description = "Registro de peso del paciente en un día")
public record RegistroResponse(
        @Schema(example = "2027-03-15") LocalDate fecha,
        @Schema(example = "67.30") BigDecimal pesoKg,
        @Schema(example = "78.0") BigDecimal cinturaCm,
        @Schema(example = "Después de caminar") String notas) {}
