package mx.nutrisaas.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.List;
import mx.nutrisaas.admin.dto.CambioPlanRequest;
import mx.nutrisaas.admin.dto.ConsultorioAdminDetalle;
import mx.nutrisaas.admin.dto.ConsultorioAdminResumen;
import mx.nutrisaas.admin.dto.PeriodoAdminResponse;
import mx.nutrisaas.admin.dto.RegistrarPagoRequest;
import mx.nutrisaas.admin.dto.SuspenderRequest;
import mx.nutrisaas.admin.service.ConsultoriosAdminService;
import mx.nutrisaas.shared.dto.PaginaResponse;
import mx.nutrisaas.suscripciones.domain.SituacionSuscripcion;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/consultorios")
@PreAuthorize("hasRole('ADMIN')")
@Validated
@Tag(name = "Administración", description = "Panel del administrador de la plataforma (HU-29). Solo cifras agregadas.")
public class AdminConsultoriosController {

    private final ConsultoriosAdminService servicio;

    public AdminConsultoriosController(ConsultoriosAdminService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(
            summary = "Lista de consultorios",
            description = "Paginada, con situación, nutriólogos, pacientes activos y fecha de vencimiento. `q` busca en el "
                    + "consultorio y en su responsable; `atencion=true` deja solo los que requieren atención (por vencer, vencidos y suspendidos), por fecha de vencimiento. El «vence» va vacío si el consultorio está suspendido.")
    public PaginaResponse<ConsultorioAdminResumen> listar(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) SituacionSuscripcion situacion,
            @RequestParam(required = false) Short planId,
            @RequestParam(defaultValue = "false") boolean atencion,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size) {
        return servicio.listar(q, situacion, planId, atencion, page, size);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalle de un consultorio", description = "Suscripción, datos del consultorio y su responsable, y uso agregado.")
    public ConsultorioAdminDetalle detalle(@PathVariable Long id) {
        return servicio.detalle(id);
    }

    @GetMapping("/{id}/periodos")
    @Operation(summary = "Historial de periodos", description = "Con su pago, o «Prueba», o «Cancelado (cambio de plan)».")
    public List<PeriodoAdminResponse> periodos(@PathVariable Long id) {
        return servicio.periodos(id);
    }

    @PostMapping("/{id}/pagos")
    @Operation(
            summary = "Registra un pago y extiende la suscripción",
            description = "Crea el periodo que empieza en max(hoy, fin del último periodo no cancelado) y dura `meses` (1 a 12), "
                    + "con el precio del catálogo de ese momento, y el pago ligado a él. Si el consultorio estaba vencido, "
                    + "la escritura se habilita de inmediato.")
    public ResponseEntity<PeriodoAdminResponse> registrarPago(@PathVariable Long id, @Valid @RequestBody RegistrarPagoRequest solicitud) {
        PeriodoAdminResponse periodo = servicio.registrarPago(id, solicitud);
        return ResponseEntity.created(URI.create("/api/admin/consultorios/" + id + "/periodos")).body(periodo);
    }

    @PostMapping("/{id}/cambio-plan")
    @Operation(
            summary = "Cambia el plan",
            description = "Inmediato y sin prorrateo: cancela el periodo vigente y crea [hoy, fin anterior) con el plan nuevo. "
                    + "Responde 409 LIMITE_PACIENTES si el plan nuevo es menor que los pacientes activos.")
    public ConsultorioAdminDetalle cambiarPlan(@PathVariable Long id, @Valid @RequestBody CambioPlanRequest solicitud) {
        return servicio.cambiarPlan(id, solicitud);
    }

    @PostMapping("/{id}/suspender")
    @Operation(
            summary = "Suspende el consultorio",
            description = "Exige un motivo. Su personal no puede iniciar sesión y sus sesiones abiertas se revocan; los pacientes "
                    + "siguen usando la app y no se borra ningún dato.")
    public ConsultorioAdminDetalle suspender(@PathVariable Long id, @Valid @RequestBody SuspenderRequest solicitud) {
        return servicio.suspender(id, solicitud);
    }

    @PostMapping("/{id}/reactivar")
    @Operation(summary = "Reactiva un consultorio suspendido")
    public ConsultorioAdminDetalle reactivar(@PathVariable Long id) {
        return servicio.reactivar(id);
    }
}
