package mx.nutrisaas.planes.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import mx.nutrisaas.planes.domain.EstadoPlan;

@Schema(description = "Plan de alimentación con su requerimiento; el estado y los hidratos se calculan")
public record PlanResponse(
        Long id,
        @Schema(description = "Nulo en una plantilla") Long pacienteId,
        Long consultaId,
        @Schema(description = "Autor del plan") Long nutriologoId,
        String nombre,
        EstadoPlan estado,
        @Schema(example = "Borrador") String estadoEtiqueta,
        @Schema(example = "neutro") String estadoVariante,
        @Schema(description = "Solo plantillas y borradores se editan") boolean editable,
        String formulaGeb,
        BigDecimal factorActividad,
        BigDecimal kcalObjetivo,
        BigDecimal proteinaPct,
        BigDecimal lipidosPct,
        @Schema(description = "100 − proteínas − lípidos", example = "50.0") BigDecimal hidratosPct,
        LocalDate vigenteDesde,
        LocalDate vigenteHasta) {}
