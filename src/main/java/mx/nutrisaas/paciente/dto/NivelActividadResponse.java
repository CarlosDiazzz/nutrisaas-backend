package mx.nutrisaas.paciente.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

@Schema(description = "Nivel de actividad física del catálogo")
public record NivelActividadResponse(
        @Schema(example = "SEDENTARIO") String codigo,
        @Schema(example = "Sedentario o actividad ligera (PAL 1.40–1.69)") String descripcion,
        @Schema(example = "1.55") BigDecimal factorSugerido) {}
