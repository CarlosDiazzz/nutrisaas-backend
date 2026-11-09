package mx.nutrisaas.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import mx.nutrisaas.suscripciones.domain.MetodoPago;

@Schema(description = "Pago registrado a mano por el administrador; origina un periodo nuevo")
public record RegistrarPagoRequest(
        @Schema(example = "2") @NotNull(message = "Elige el plan") Short planId,
        @Schema(example = "1") @NotNull(message = "Indica los meses") @Min(value = 1, message = "Los meses van de 1 a 12") @Max(value = 12, message = "Los meses van de 1 a 12") Integer meses,
        @Schema(description = "Lo que realmente se cobró; la interfaz propone precio × meses", example = "499.00")
                @NotNull(message = "El monto es obligatorio") @DecimalMin(value = "0.01", message = "El monto debe ser mayor a 0") BigDecimal monto,
        @Schema(example = "TRANSFERENCIA") @NotNull(message = "Elige el método de pago") MetodoPago metodo,
        @Schema(example = "SPEI 8827331") @Size(max = 80, message = "La referencia no puede pasar de 80 caracteres") String referencia,
        @Schema(example = "2026-11-08") @NotNull(message = "La fecha de pago es obligatoria") LocalDate pagadoEl,
        @Size(max = 255, message = "Las notas no pueden pasar de 255 caracteres") String notas) {}
