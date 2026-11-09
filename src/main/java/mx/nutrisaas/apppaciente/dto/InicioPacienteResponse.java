package mx.nutrisaas.apppaciente.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import mx.nutrisaas.progreso.dto.PesoRegistrado.Origen;

@Schema(description = "Pantalla de inicio de la app: cita, menú de hoy, último peso y avisos. Todo en la zona del consultorio")
public record InicioPacienteResponse(
        @Schema(example = "Ana") String nombre,
        @Schema(description = "Hoy en la zona horaria del consultorio", example = "2027-03-15") LocalDate hoy,
        @Schema(example = "America/Mexico_City") String zonaHoraria,
        @Schema(description = "Nula si no hay una cita pendiente") ProximaCita proximaCita,
        @Schema(description = "Nulo si el paciente no tiene un plan vigente") MenuDeHoy menuHoy,
        @Schema(description = "Nulo si no hay ningún peso registrado") UltimoPeso ultimoPeso,
        @Schema(description = "Avisos de la bandeja que el paciente no ha leído", example = "2") long avisosSinLeer) {

    public record ProximaCita(
            @Schema(example = "2027-03-18T16:00:00Z") Instant inicio,
            @Schema(example = "2027-03-18T16:45:00Z") Instant fin,
            @Schema(example = "Laura Méndez Torres") String nutriologo,
            @Schema(example = "NutriSalud") String consultorio) {}

    public record MenuDeHoy(
            @Schema(example = "Plan febrero 2027") String plan,
            @Schema(description = "Energía objetivo del plan", example = "1600.0") BigDecimal kcalObjetivo,
            @Schema(description = "1 = lunes … 7 = domingo", example = "1") int diaSemana,
            List<TiempoDeHoy> tiempos) {}

    public record TiempoDeHoy(
            @Schema(example = "DESAYUNO") String tiempoComida,
            @Schema(example = "Desayuno") String nombre,
            @Schema(description = "Nombres de los alimentos unidos con comas y «y»", example = "Huevo entero, Tortilla de maíz y Jitomate")
                    String resumen,
            @Schema(description = "Energía del tiempo según la distribución del plan", example = "440.0") BigDecimal kcal) {}

    public record UltimoPeso(
            @Schema(example = "67.3") BigDecimal pesoKg,
            @Schema(example = "2027-03-15") LocalDate fecha,
            @Schema(description = "Quién lo capturó", example = "PACIENTE") Origen origen) {}
}
