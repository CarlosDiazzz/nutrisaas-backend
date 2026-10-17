package mx.nutrisaas.planes.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import mx.nutrisaas.planes.domain.EstadoPlan;

@Schema(description = "Fila del listado «Planes de alimentación»")
public record PlanListadoResponse(
        Long id,
        String nombre,
        EstadoPlan estado,
        String estadoEtiqueta,
        String estadoVariante,
        @Schema(description = "Nulo en una plantilla") Long pacienteId,
        @Schema(example = "Ana López Ruiz") String pacienteNombre,
        BigDecimal kcalObjetivo,
        BigDecimal proteinaPct,
        BigDecimal lipidosPct,
        BigDecimal hidratosPct,
        LocalDate vigenteDesde,
        LocalDate vigenteHasta,
        @Schema(description = "Última modificación") java.time.Instant actualizadoEn,
        Long autorId,
        @Schema(example = "Laura Méndez") String autorNombre,
        @Schema(description = "true si el usuario es el autor (solo él edita y elimina una plantilla)") boolean esMio) {}
