package mx.nutrisaas.planes.mapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import mx.nutrisaas.planes.domain.EstadoPlan;
import mx.nutrisaas.planes.domain.PlanAlimentacion;
import mx.nutrisaas.planes.dto.PlanResponse;
import mx.nutrisaas.planes.dto.PlanResumenResponse;
import org.springframework.stereotype.Component;

@Component
public class PlanMapper {

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);

    public PlanResponse aResponse(PlanAlimentacion plan, LocalDate hoy, Long usuarioId) {
        EstadoPlan estado = plan.estado(hoy);
        return new PlanResponse(
                plan.getId(),
                plan.getPacienteId(),
                plan.getConsultaId(),
                plan.getNutriologoId(),
                plan.getNombre(),
                estado,
                estado.etiqueta(),
                estado.variante(),
                plan.esEditable() && plan.puedeModificarla(usuarioId),
                plan.getFormulaGeb(),
                plan.getFactorActividad(),
                plan.getKcalObjetivo(),
                plan.getProteinaPct(),
                plan.getLipidosPct(),
                CIEN.subtract(plan.getProteinaPct()).subtract(plan.getLipidosPct()),
                plan.getVigenteDesde(),
                plan.getVigenteHasta());
    }

    public PlanResumenResponse aResumen(PlanAlimentacion plan, LocalDate hoy) {
        EstadoPlan estado = plan.estado(hoy);
        return new PlanResumenResponse(
                plan.getId(),
                plan.getNombre(),
                estado,
                estado.etiqueta(),
                estado.variante(),
                plan.getKcalObjetivo(),
                plan.getVigenteDesde(),
                plan.getVigenteHasta());
    }
}
