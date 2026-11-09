package mx.nutrisaas.notificaciones.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import mx.nutrisaas.notificaciones.dto.NotificacionResponse;
import mx.nutrisaas.notificaciones.service.NotificacionService;
import mx.nutrisaas.shared.dto.PaginaResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/paciente/notificaciones")
@Validated
@PreAuthorize("hasRole('PACIENTE')")
@Tag(name = "Notificaciones", description = "Bandeja de avisos del paciente (HU-28)")
public class NotificacionController {

    private static final int TAMANO_MAXIMO = 50;

    private final NotificacionService servicio;

    public NotificacionController(NotificacionService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Bandeja de avisos, de la más reciente a la más antigua", description = "Paginada desde la página 0.")
    public PaginaResponse<NotificacionResponse> listar(
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "La página no puede ser negativa") int page,
            @RequestParam(defaultValue = "20")
                    @Min(value = 1, message = "El tamaño debe ser al menos 1")
                    @Max(value = TAMANO_MAXIMO, message = "El tamaño máximo es 50")
                    int size) {
        return servicio.listar(page, size);
    }

    @PatchMapping("/{id}/leida")
    @Operation(summary = "Marca un aviso como leído", description = "Un aviso de otro usuario responde 404.")
    public NotificacionResponse marcarLeida(@PathVariable Long id) {
        return servicio.marcarLeida(id);
    }

    @PostMapping("/leer-todas")
    @Operation(summary = "Marca todos los avisos propios como leídos")
    public ResponseEntity<Void> marcarTodasLeidas() {
        servicio.marcarTodasLeidas();
        return ResponseEntity.noContent().build();
    }
}
