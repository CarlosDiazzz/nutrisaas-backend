package mx.nutrisaas.paciente.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "Antecedentes y datos clínicos del paciente")
public record ExpedienteRequest(
        @Schema(example = "Madre con diabetes tipo 2.") @Size(max = 4000, message = "El texto no puede pasar de 4000 caracteres") String antecedentesHeredofamiliares,
        @Schema(example = "Ninguno relevante.") @Size(max = 4000, message = "El texto no puede pasar de 4000 caracteres") String antecedentesPatologicos,
        @Schema(example = "Multivitamínico diario.") @Size(max = 4000, message = "El texto no puede pasar de 4000 caracteres") String medicamentos,
        @Schema(example = "Omite el desayuno; cena tarde.") @Size(max = 4000, message = "El texto no puede pasar de 4000 caracteres") String habitosAlimentarios,
        @Schema(description = "Código del catálogo /api/niveles-actividad", example = "SEDENTARIO") @Size(max = 20, message = "El código no es válido") String nivelActividad,
        @Schema(example = "Reducir 5 kg") @Size(max = 255, message = "El objetivo no puede pasar de 255 caracteres") String objetivo) {}
