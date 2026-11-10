package mx.nutrisaas.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import mx.nutrisaas.admin.dto.PlanAdminRequest;
import mx.nutrisaas.admin.dto.PlanAdminResponse;
import mx.nutrisaas.admin.service.PlanesAdminService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/planes")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Administración", description = "Panel del administrador de la plataforma (HU-29). Solo cifras agregadas.")
public class AdminPlanesController {

    private final PlanesAdminService servicio;

    public AdminPlanesController(PlanesAdminService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Catálogo de planes", description = "Todos, activos o no, con cuántos consultorios lo tienen en su periodo vigente.")
    public List<PlanAdminResponse> listar() {
        return servicio.listar();
    }

    @PostMapping
    @Operation(summary = "Crea un plan", description = "Queda activo. Un máximo vacío significa ilimitado.")
    public ResponseEntity<PlanAdminResponse> crear(@Valid @RequestBody PlanAdminRequest solicitud) {
        PlanAdminResponse plan = servicio.crear(solicitud);
        return ResponseEntity.created(URI.create("/api/admin/planes/" + plan.id())).body(plan);
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Edita un plan",
            description = "Cambiar el precio no afecta a los periodos ya creados. No se puede desactivar el último plan activo "
                    + "ni renombrar el plan de la prueba gratuita.")
    public PlanAdminResponse editar(@PathVariable Short id, @Valid @RequestBody PlanAdminRequest solicitud) {
        return servicio.editar(id, solicitud);
    }
}
