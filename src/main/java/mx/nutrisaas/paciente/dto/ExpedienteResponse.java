package mx.nutrisaas.paciente.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Antecedentes y datos clínicos del paciente")
public record ExpedienteResponse(
        @Schema(example = "Madre con diabetes tipo 2.") String antecedentesHeredofamiliares,
        @Schema(example = "Ninguno relevante.") String antecedentesPatologicos,
        @Schema(example = "Multivitamínico diario.") String medicamentos,
        @Schema(example = "Omite el desayuno; cena tarde.") String habitosAlimentarios,
        @Schema(example = "SEDENTARIO") String nivelActividad,
        @Schema(example = "Sedentario o actividad ligera (PAL 1.40–1.69)") String nivelActividadDescripcion,
        @Schema(example = "Reducir 5 kg") String objetivo) {}
