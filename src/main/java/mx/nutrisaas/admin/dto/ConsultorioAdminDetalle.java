package mx.nutrisaas.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import mx.nutrisaas.suscripciones.domain.SituacionSuscripcion;

@Schema(description = "Detalle de un consultorio para el administrador. Nunca incluye datos de pacientes.")
public record ConsultorioAdminDetalle(
        Long id,
        @Schema(example = "NutriSalud") String nombre,
        @Schema(example = "ACTIVO") String estado,
        SituacionSuscripcion situacion,
        @Schema(description = "Por qué se suspendió; solo si está suspendido") String motivoSuspension,
        Suscripcion suscripcion,
        Consultorio consultorio,
        Uso uso) {

    public record Suscripcion(
            Plan plan,
            @Schema(description = "Periodo vigente; nulo si está vencida") Periodo periodo,
            @Schema(description = "Último día con servicio de la cadena de periodos", example = "2026-11-30") LocalDate vence,
            @Schema(example = "23") long diasRestantes,
            Limite pacientes,
            Limite nutriologos,
            @Schema(description = "Cuándo empezaría el periodo de un pago registrado hoy: max(hoy, vence + 1)", example = "2026-12-01")
                    LocalDate nuevoPeriodoInicia) {}

    public record Plan(
            Short id,
            String nombre,
            BigDecimal precioMensual,
            @Schema(description = "null = ilimitado") Integer maxPacientes,
            @Schema(description = "null = ilimitado") Integer maxNutriologos) {}

    public record Periodo(LocalDate inicio, LocalDate vence, boolean esPrueba) {}

    public record Limite(long activos, @Schema(description = "null = ilimitado") Integer maximo) {}

    public record Consultorio(
            @Schema(example = "Laura Méndez Torres") String responsable,
            @Schema(example = "laura@nutrisalud.mx") String correoResponsable,
            @Schema(example = "2026-09-01") LocalDate altaEl,
            @Schema(example = "America/Mexico_City") String zonaHoraria,
            String telefono,
            String direccion) {}

    public record Uso(
            long nutriologos,
            long pacientesActivos,
            long pacientesConAppMovil,
            long planesVigentes,
            long citasEstaSemana) {}
}
