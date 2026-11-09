package mx.nutrisaas.suscripciones.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import mx.nutrisaas.suscripciones.dto.PlanSuscripcionResponse;
import mx.nutrisaas.suscripciones.dto.SolicitudCambioPlanRequest;
import mx.nutrisaas.suscripciones.dto.SuscripcionResponse;
import mx.nutrisaas.suscripciones.service.SuscripcionService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/suscripcion")
@PreAuthorize("hasRole('NUTRIOLOGO')")
@Tag(name = "Suscripción", description = "Suscripción del consultorio del nutriólogo (HU-30)")
public class SuscripcionController {

    private final SuscripcionService servicio;

    public SuscripcionController(SuscripcionService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(
            summary = "Suscripción del consultorio",
            description = "Plan, periodo vigente (`inicio` y `vence`, el último día con servicio), situación, días "
                    + "restantes, pacientes y nutriólogos activos contra su máximo, siguiente pago e instrucciones de "
                    + "pago. Sigue funcionando con la suscripción vencida.")
    public SuscripcionResponse obtener() {
        return servicio.obtenerActual();
    }

    @GetMapping("/planes")
    @Operation(summary = "Planes activos", description = "Con el plan del periodo vigente marcado como `actual`.")
    public List<PlanSuscripcionResponse> listarPlanes() {
        return servicio.listarPlanes();
    }

    @PostMapping("/solicitudes")
    @Operation(
            summary = "Solicita un cambio de plan",
            description = "Envía un correo al administrador y lo deja en la bitácora. El administrador aplica el cambio "
                    + "desde su panel. Sigue permitido con la suscripción vencida.")
    public ResponseEntity<Void> solicitarCambio(@Valid @RequestBody SolicitudCambioPlanRequest solicitud) {
        servicio.solicitarCambioDePlan(solicitud);
        return ResponseEntity.accepted().build();
    }
}
