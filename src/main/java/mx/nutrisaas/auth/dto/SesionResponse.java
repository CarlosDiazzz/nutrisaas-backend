package mx.nutrisaas.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Sesión iniciada. El token de renovación viaja en la cookie httpOnly 'refresh_token'.")
public record SesionResponse(
        @Schema(description = "JWT de acceso, para el encabezado Authorization: Bearer") String tokenAcceso,
        @Schema(example = "Bearer") String tipo,
        @Schema(description = "Vigencia del token de acceso en segundos", example = "900") long expiraEnSegundos,
        UsuarioResponse usuario) {}
