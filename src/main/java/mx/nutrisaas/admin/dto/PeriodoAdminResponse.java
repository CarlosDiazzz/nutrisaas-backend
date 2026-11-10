package mx.nutrisaas.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(description = "Periodo del historial de suscripción de un consultorio, con su pago si lo tiene")
public record PeriodoAdminResponse(
        Long id,
        @Schema(example = "2026-11-01") LocalDate inicio,
        @Schema(description = "Último día con servicio", example = "2026-11-30") LocalDate vence,
        @Schema(example = "Profesional") String plan,
        @Schema(description = "Precio pactado en ese periodo", example = "499.00") BigDecimal precioMensual,
        boolean esPrueba,
        @Schema(description = "Cancelado por un cambio de plan") boolean cancelado,
        @Schema(description = "null en la prueba y en un periodo creado por un cambio de plan") Pago pago) {

    public record Pago(
            @Schema(example = "499.00") BigDecimal monto,
            @Schema(example = "TRANSFERENCIA") String metodo,
            @Schema(example = "SPEI 8827331") String referencia,
            @Schema(example = "2026-11-08") LocalDate pagadoEl,
            String notas) {}
}
