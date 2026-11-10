package mx.nutrisaas.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Consultorios con un periodo vigente al cierre de un mes (el mes en curso, al día de hoy)")
public record PuntoMesResponse(
        @Schema(example = "2026-10") String mes, @Schema(example = "14") long activos) {}
