package mx.nutrisaas.planes.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import mx.nutrisaas.planes.domain.EstadoPlan;

/** Fila de la lista de planes de un paciente. */
public record PlanResumenResponse(
        Long id,
        String nombre,
        EstadoPlan estado,
        String estadoEtiqueta,
        String estadoVariante,
        BigDecimal kcalObjetivo,
        LocalDate vigenteDesde,
        LocalDate vigenteHasta) {}
