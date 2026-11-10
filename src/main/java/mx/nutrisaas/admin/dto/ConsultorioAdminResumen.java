package mx.nutrisaas.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import mx.nutrisaas.suscripciones.domain.SituacionSuscripcion;

@Schema(description = "Fila de la lista de consultorios: solo datos del consultorio, de su responsable y conteos")
public record ConsultorioAdminResumen(
        Long id,
        @Schema(example = "NutriSalud") String nombre,
        @Schema(description = "Nutriólogo responsable (necesario para cobrar)", example = "Laura Méndez Torres") String responsable,
        Short planId,
        @Schema(example = "Profesional") String plan,
        @Schema(description = "El plan del periodo vigente es una prueba gratuita") boolean enPrueba,
        SituacionSuscripcion situacion,
        @Schema(example = "3") long nutriologos,
        @Schema(example = "142") long pacientesActivos,
        @Schema(description = "Último día con servicio; nulo si el consultorio está suspendido", example = "2026-11-30")
                LocalDate vence) {}
