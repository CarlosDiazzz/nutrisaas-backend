package mx.nutrisaas.suscripciones.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import mx.nutrisaas.suscripciones.domain.SituacionSuscripcion;

@Schema(description = "Suscripción del consultorio: plan, periodo vigente, situación, uso de los límites y siguiente pago")
public record SuscripcionResponse(
        @Schema(example = "AL_CORRIENTE") SituacionSuscripcion situacion,
        @Schema(description = "Con la suscripción vencida el personal solo puede consultar") boolean soloLectura,
        @Schema(description = "Último día con servicio (de la cadena de periodos contiguos)", example = "2026-11-30")
                LocalDate vence,
        @Schema(description = "Días que faltan para el primer día sin servicio; 0 si no hay periodo vigente", example = "23")
                long diasRestantes,
        Plan plan,
        @Schema(description = "Periodo vigente; null si la suscripción está vencida") Periodo periodo,
        Uso pacientes,
        Uso nutriologos,
        @Schema(description = "null si el consultorio nunca tuvo periodos") SiguientePago siguientePago,
        @Schema(description = "Texto de «¿Cómo pagar?», tomado de la configuración") String instruccionesPago) {

    @Schema(description = "Plan del periodo vigente (o el último, si está vencida)")
    public record Plan(
            Short id,
            @Schema(example = "Profesional") String nombre,
            @Schema(example = "499.00") BigDecimal precioMensual,
            @Schema(description = "null = ilimitado", example = "150") Integer maxPacientes,
            @Schema(description = "null = ilimitado", example = "3") Integer maxNutriologos) {}

    public record Periodo(
            @Schema(example = "2026-11-01") LocalDate inicio,
            @Schema(example = "2026-11-30") LocalDate vence,
            boolean esPrueba) {}

    public record Uso(
            @Schema(example = "142") long activos,
            @Schema(description = "null = ilimitado", example = "150") Integer maximo) {}

    public record SiguientePago(
            @Schema(description = "Primer día del siguiente periodo", example = "2026-12-01") LocalDate desde,
            @Schema(example = "499.00") BigDecimal monto) {}
}
