package mx.nutrisaas.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import mx.nutrisaas.auth.dto.LoginRequest;
import mx.nutrisaas.auth.dto.RegistroRequest;
import mx.nutrisaas.auth.dto.ResultadoSesion;
import mx.nutrisaas.auth.dto.SesionResponse;
import mx.nutrisaas.auth.dto.UsuarioResponse;
import mx.nutrisaas.auth.service.AuthService;
import mx.nutrisaas.shared.exception.NoAutenticadoException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Autenticación", description = "Registro, inicio de sesión y renovación de la sesión")
public class AuthController {

    private final AuthService servicio;
    private final CookieTokenRenovacion cookies;

    public AuthController(AuthService servicio, CookieTokenRenovacion cookies) {
        this.servicio = servicio;
        this.cookies = cookies;
    }

    @PostMapping("/registro")
    @Operation(
            summary = "Registra un consultorio con su nutriólogo responsable",
            description = "Crea consultorio, usuario y nutriólogo en una transacción y responde como el login. "
                    + "Responde 409 si el correo ya tiene una cuenta.")
    public ResponseEntity<SesionResponse> registrar(@Valid @RequestBody RegistroRequest solicitud) {
        ResultadoSesion resultado = servicio.registrar(solicitud);
        return conCookie(ResponseEntity.created(URI.create("/api/auth/yo")), resultado);
    }

    @PostMapping("/login")
    @Operation(
            summary = "Inicia sesión",
            description = "Entrega el token de acceso (15 min) y la cookie httpOnly de renovación (7 días). "
                    + "Tras 5 intentos fallidos la cuenta se bloquea 15 minutos.")
    public ResponseEntity<SesionResponse> iniciarSesion(@Valid @RequestBody LoginRequest solicitud) {
        return conCookie(ResponseEntity.ok(), servicio.iniciarSesion(solicitud));
    }

    @PostMapping("/refresh")
    @Operation(
            summary = "Renueva la sesión",
            description = "Rota el token de renovación de la cookie. Reutilizar un token ya usado revoca la sesión completa.")
    public ResponseEntity<SesionResponse> renovar(
            @CookieValue(name = CookieTokenRenovacion.NOMBRE, required = false) String tokenRenovacion) {
        if (tokenRenovacion == null || tokenRenovacion.isBlank()) {
            throw new NoAutenticadoException("Tu sesión expiró. Inicia sesión de nuevo.");
        }
        return conCookie(ResponseEntity.ok(), servicio.renovar(tokenRenovacion));
    }

    @PostMapping("/logout")
    @Operation(summary = "Cierra la sesión: revoca la familia del token de renovación y borra la cookie")
    public ResponseEntity<Void> cerrarSesion(
            @CookieValue(name = CookieTokenRenovacion.NOMBRE, required = false) String tokenRenovacion) {
        servicio.cerrarSesion(tokenRenovacion);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookies.borrar().toString())
                .build();
    }

    @GetMapping("/yo")
    @PreAuthorize("hasAnyRole('NUTRIOLOGO', 'ADMIN')")
    @Operation(summary = "Datos del usuario autenticado y de su consultorio")
    public UsuarioResponse obtenerUsuarioActual() {
        return servicio.obtenerUsuarioActual();
    }

    private ResponseEntity<SesionResponse> conCookie(ResponseEntity.BodyBuilder respuesta, ResultadoSesion resultado) {
        return respuesta
                .header(HttpHeaders.SET_COOKIE, cookies.crear(resultado.tokenRenovacion()).toString())
                .body(resultado.sesion());
    }
}
