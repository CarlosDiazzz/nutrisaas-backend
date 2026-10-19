package mx.nutrisaas.notificaciones.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import mx.nutrisaas.notificaciones.domain.PlataformaPush;

@Schema(description = "Teléfono que recibirá las notificaciones push")
public record DispositivoRequest(
        @Schema(example = "ExponentPushToken[xxxxxxxxxxxxxxxxxxxxxx]")
                @NotBlank(message = "El token es obligatorio")
                @Size(max = 255, message = "El token no puede pasar de 255 caracteres")
                @Pattern(regexp = "^(Exponent|Expo)PushToken\\[[^\\]]+]$", message = "El token no es válido")
                String expoPushToken,
        @Schema(example = "ANDROID") @NotNull(message = "La plataforma es obligatoria") PlataformaPush plataforma) {}
