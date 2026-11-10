package mx.nutrisaas.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import mx.nutrisaas.admin.dto.PuntoMesResponse;
import mx.nutrisaas.admin.dto.ResumenAdminResponse;
import mx.nutrisaas.admin.service.ResumenAdminService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/resumen")
@PreAuthorize("hasRole('ADMIN')")
@Validated
@Tag(name = "Administración", description = "Panel del administrador de la plataforma (HU-29). Solo cifras agregadas.")
public class AdminResumenController {

    private final ResumenAdminService servicio;

    public AdminResumenController(ResumenAdminService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(
            summary = "Métricas del panel",
            description = "Consultorios activos (de pago y en prueba), ingreso mensual recurrente, por vencer en 7 días, "
                    + "suspendidos o vencidos, uso de la plataforma y los que requieren atención. Todo es calculado.")
    public ResumenAdminResponse resumen() {
        return servicio.resumen();
    }

    @GetMapping("/consultorios-por-mes")
    @Operation(summary = "Consultorios activos al cierre de cada mes", description = "Serie para la gráfica de barras del panel.")
    public List<PuntoMesResponse> consultoriosPorMes(
            @RequestParam(defaultValue = "6") @Min(1) @Max(24) int meses) {
        return servicio.consultoriosPorMes(meses);
    }
}
