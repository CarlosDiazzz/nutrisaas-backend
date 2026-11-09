package mx.nutrisaas.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Sesión móvil. A diferencia de la web, el token de renovación viaja en el cuerpo.")
public record SesionMovilResponse(
        @Schema(description = "JWT de acceso, para el encabezado Authorization: Bearer") String accessToken,
        @Schema(description = "Token de renovación opaco; se rota en cada uso y dura 30 días") String refreshToken,
        @Schema(description = "Vigencia del token de acceso en segundos", example = "900") long expiraEn) {}
