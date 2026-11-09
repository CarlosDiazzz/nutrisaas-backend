package mx.nutrisaas.invitaciones.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import mx.nutrisaas.invitaciones.dto.InvitacionRequest;
import mx.nutrisaas.invitaciones.dto.InvitacionResponse;
import mx.nutrisaas.invitaciones.service.InvitacionService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pacientes/{pacienteId}/invitacion")
@PreAuthorize("hasRole('NUTRIOLOGO')")
@Tag(name = "Invitaciones", description = "Cuenta de la aplicación móvil de un paciente (HU-23)")
public class InvitacionController {

    private final InvitacionService servicio;

    public InvitacionController(InvitacionService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(
            summary = "Estado de la cuenta móvil del paciente",
            description = "SIN_CUENTA, PENDIENTE (con fecha de vencimiento), VENCIDA o ACTIVA. Se calcula; no se guarda.")
    public InvitacionResponse obtenerEstado(@PathVariable Long pacienteId) {
        return servicio.obtenerEstado(pacienteId);
    }

    @PostMapping
    @Operation(
            summary = "Invita al paciente a la aplicación móvil",
            description = "Genera un código de 8 caracteres que vence en 7 días y lo envía por correo. Si ya había "
                    + "una invitación pendiente, la revoca. Si el paciente ya tiene cuenta, restablece su acceso "
                    + "(el correo debe ser el de la cuenta). Responde 409 si el correo pertenece a otra cuenta.")
    public InvitacionResponse invitar(@PathVariable Long pacienteId, @Valid @RequestBody InvitacionRequest solicitud) {
        return servicio.invitar(pacienteId, solicitud);
    }

    @DeleteMapping
    @Operation(summary = "Revoca la invitación pendiente", description = "Sin invitación pendiente no hace nada.")
    public ResponseEntity<Void> revocar(@PathVariable Long pacienteId) {
        servicio.revocar(pacienteId);
        return ResponseEntity.noContent().build();
    }
}
