package mx.nutrisaas.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import mx.nutrisaas.auth.dto.LoginMovilRequest;
import mx.nutrisaas.auth.dto.RenovacionMovilRequest;
import mx.nutrisaas.auth.dto.SesionMovilResponse;
import mx.nutrisaas.auth.service.AuthMovilService;
import mx.nutrisaas.invitaciones.dto.ActivarCuentaRequest;
import mx.nutrisaas.invitaciones.service.ActivacionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Autenticación de la app móvil. La autorización por rol la define {@code SecurityConfig} por URL. */
@RestController
@RequestMapping("/api/auth/movil")
@Tag(name = "Autenticación móvil", description = "Activación de cuenta, inicio de sesión y renovación del paciente")
public class AuthMovilController {

    private final AuthMovilService autenticacion;
    private final ActivacionService activacion;

    public AuthMovilController(AuthMovilService autenticacion, ActivacionService activacion) {
        this.autenticacion = autenticacion;
        this.activacion = activacion;
    }

    @PostMapping("/activar")
    @Operation(
            summary = "Activa la cuenta del paciente con el código de su invitación",
            description = "Crea la cuenta (o restablece la contraseña si ya existía) y responde como el inicio de sesión. "
                    + "Un código inválido, vencido, usado o revocado responde siempre 400 con el mismo mensaje. "
                    + "Tras 10 intentos fallidos desde la misma IP en 15 minutos responde 429.")
    public SesionMovilResponse activar(@Valid @RequestBody ActivarCuentaRequest solicitud, HttpServletRequest peticion) {
        return activacion.activar(solicitud, peticion.getRemoteAddr());
    }

    @PostMapping("/login")
    @Operation(
            summary = "Inicia sesión en la app móvil",
            description = "Solo cuentas de paciente: con credenciales correctas de otro rol responde 403. "
                    + "Tras 5 intentos fallidos la cuenta se bloquea 15 minutos.")
    public SesionMovilResponse iniciarSesion(@Valid @RequestBody LoginMovilRequest solicitud) {
        return autenticacion.iniciarSesion(solicitud);
    }

    @PostMapping("/refresh")
    @Operation(
            summary = "Renueva la sesión móvil",
            description = "Rota el token de renovación (30 días). Reutilizar un token ya usado revoca la sesión completa.")
    public SesionMovilResponse renovar(@Valid @RequestBody RenovacionMovilRequest solicitud) {
        return autenticacion.renovar(solicitud.refreshToken());
    }

    @PostMapping("/logout")
    @Operation(summary = "Cierra la sesión móvil: revoca la familia del token de renovación")
    public ResponseEntity<Void> cerrarSesion(@Valid @RequestBody RenovacionMovilRequest solicitud) {
        autenticacion.cerrarSesion(solicitud.refreshToken());
        return ResponseEntity.noContent().build();
    }
}
