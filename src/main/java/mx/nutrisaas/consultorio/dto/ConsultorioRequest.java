package mx.nutrisaas.consultorio.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import mx.nutrisaas.shared.validation.ZonaHoraria;

@Schema(description = "Datos editables del consultorio")
public record ConsultorioRequest(
        @Schema(example = "NutriSalud") @NotBlank(message = "El nombre del consultorio es obligatorio") @Size(max = 150, message = "El nombre no puede pasar de 150 caracteres") String nombre,
        @Schema(example = "9511234567") @Pattern(regexp = "^[0-9]{10}$", message = "El teléfono debe tener 10 dígitos") String telefono,
        @Schema(example = "Av. Universidad 100, Oaxaca") @Size(max = 255, message = "La dirección no puede pasar de 255 caracteres") String direccion,
        @Schema(example = "America/Mexico_City") @NotBlank(message = "La zona horaria es obligatoria") @ZonaHoraria String zonaHoraria) {}
