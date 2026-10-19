package mx.nutrisaas.apppaciente.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Datos del paciente que usa la app: él, su nutriólogo, su consultorio y su consentimiento")
public record YoResponse(Paciente paciente, Nutriologo nutriologo, Consultorio consultorio, Consentimiento consentimiento) {

    public record Paciente(
            @Schema(example = "15") Long id,
            @Schema(example = "Ana") String nombre,
            @Schema(example = "Ana López Ruiz") String nombreCompleto,
            @Schema(description = "Correo de la cuenta de la app", example = "ana.lopez@correo.mx") String email) {}

    public record Nutriologo(@Schema(example = "Laura Méndez Torres") String nombreCompleto) {}

    public record Consultorio(
            @Schema(example = "NutriSalud") String nombre,
            @Schema(example = "9511002030") String telefono,
            @Schema(example = "Calle Macedonio Alcalá 100, Centro, Oaxaca de Juárez") String direccion,
            @Schema(description = "Las fechas de la app se muestran en esta zona, no en la del teléfono", example = "America/Mexico_City")
                    String zonaHoraria) {}

    @Schema(description = "Aviso de privacidad aceptado; nulo si no hay un consentimiento vigente")
    public record Consentimiento(
            @Schema(example = "1.0") String version,
            @Schema(example = "2027-02-15T16:00:00Z") Instant otorgadoEn) {}
}
