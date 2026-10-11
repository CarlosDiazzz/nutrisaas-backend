package mx.nutrisaas.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Usuario autenticado y su consultorio, para el menú lateral")
public record UsuarioResponse(
        @Schema(example = "7") Long id,
        @Schema(example = "laura@nutrisalud.mx") String email,
        @Schema(example = "NUTRIOLOGO") String rol,
        @Schema(example = "Laura") String nombre,
        @Schema(example = "Laura Méndez Ruiz") String nombreCompleto,
        ConsultorioResumen consultorio) {

    @Schema(description = "Consultorio del usuario")
    public record ConsultorioResumen(
            @Schema(example = "1") Long id,
            @Schema(example = "NutriSalud") String nombre,
            @Schema(example = "America/Mexico_City") String zonaHoraria) {}
}
