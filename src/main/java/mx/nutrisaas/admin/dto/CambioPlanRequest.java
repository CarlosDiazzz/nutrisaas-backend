package mx.nutrisaas.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Cambio de plan inmediato y sin prorrateo")
public record CambioPlanRequest(@Schema(example = "3") @NotNull(message = "Elige el plan") Short planId) {}
