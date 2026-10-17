package mx.nutrisaas.inicio.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;
import mx.nutrisaas.agenda.dto.CitaResponse;

@Schema(description = "Indicadores y citas del día para la pantalla de inicio")
public record InicioResumenResponse(
        @Schema(description = "Nombre de pila del usuario", example = "Laura") String nombre,
        @Schema(description = "Fecha de hoy en la zona horaria del consultorio", example = "2027-02-15") LocalDate fecha,
        @Schema(description = "Citas de hoy del nutriólogo, sin contar las canceladas", example = "6") long citasDeHoy,
        @Schema(example = "48") long pacientesActivos,
        @Schema(description = "Consultas del consultorio en el mes en curso", example = "31") long consultasEsteMes,
        @Schema(description = "Recordatorios enviados hoy en el consultorio", example = "5") long recordatoriosEnviadosHoy,
        @Schema(description = "Citas de hoy del nutriólogo, por hora") List<CitaResponse> citas) {}
