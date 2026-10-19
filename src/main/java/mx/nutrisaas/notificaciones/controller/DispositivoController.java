package mx.nutrisaas.notificaciones.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import mx.nutrisaas.notificaciones.dto.DispositivoRequest;
import mx.nutrisaas.notificaciones.service.DispositivoService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/paciente/dispositivos")
@PreAuthorize("hasRole('PACIENTE')")
@Tag(name = "Notificaciones", description = "Teléfonos que reciben push (HU-28)")
public class DispositivoController {

    private final DispositivoService servicio;

    public DispositivoController(DispositivoService servicio) {
        this.servicio = servicio;
    }

    @PostMapping
    @Operation(
            summary = "Registra o actualiza el token de push de este teléfono",
            description = "El token es único en el sistema: si ya existía con otra cuenta, se reasigna a esta.")
    public ResponseEntity<Void> registrar(@Valid @RequestBody DispositivoRequest solicitud) {
        servicio.registrar(solicitud);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{token}")
    @Operation(summary = "Quita el token de push propio", description = "Un token ajeno o inexistente responde 404.")
    public ResponseEntity<Void> quitar(@PathVariable String token) {
        servicio.quitar(token);
        return ResponseEntity.noContent().build();
    }
}
