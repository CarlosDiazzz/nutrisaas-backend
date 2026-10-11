package mx.nutrisaas.consultorio.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Datos del consultorio")
public record ConsultorioResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "NutriSalud") String nombre,
        @Schema(example = "9511234567") String telefono,
        @Schema(example = "Av. Universidad 100, Oaxaca") String direccion,
        @Schema(example = "America/Mexico_City") String zonaHoraria) {}
