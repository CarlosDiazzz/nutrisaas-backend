package mx.nutrisaas.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import mx.nutrisaas.admin.dto.BitacoraAdminResponse;
import mx.nutrisaas.admin.service.BitacoraAdminService;
import mx.nutrisaas.shared.dto.PaginaResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/bitacora")
@PreAuthorize("hasRole('ADMIN')")
@Validated
@Tag(name = "Administración", description = "Panel del administrador de la plataforma (HU-29). Solo cifras agregadas.")
public class AdminBitacoraController {

    private final BitacoraAdminService servicio;

    public AdminBitacoraController(BitacoraAdminService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(
            summary = "Bitácora de administración",
            description = "Solo las acciones ADMIN_* y las solicitudes de cambio de plan, de la más reciente a la más antigua.")
    public PaginaResponse<BitacoraAdminResponse> listar(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return servicio.listar(page, size);
    }
}
