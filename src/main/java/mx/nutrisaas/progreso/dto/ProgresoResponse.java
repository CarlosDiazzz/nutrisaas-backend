package mx.nutrisaas.progreso.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import mx.nutrisaas.progreso.dto.PesoRegistrado.Origen;

@Schema(description = "Serie de peso del paciente: mediciones de consulta y registros propios, más el cambio del rango")
public record ProgresoResponse(
        @Schema(example = "TODO") RangoProgreso rango,
        @Schema(description = "Inicio del rango (nulo en TODO)", example = "2027-02-15") LocalDate desde,
        @Schema(description = "Nulo si el rango no tiene ningún punto visible") Resumen resumen,
        @Schema(description = "De la fecha más antigua a la más reciente") List<Punto> puntos) {

    public record Resumen(
            @Schema(example = "72.40") BigDecimal inicioKg,
            @Schema(example = "67.30") BigDecimal actualKg,
            @Schema(description = "actual − inicio, un decimal", example = "-5.1") BigDecimal cambioKg,
            @Schema(description = "Puntos visibles: los ocultos no cuentan", example = "12") int puntos) {}

    public record Punto(
            @Schema(example = "2027-03-15") LocalDate fecha,
            @Schema(example = "67.30") BigDecimal pesoKg,
            @Schema(example = "78.0") BigDecimal cinturaCm,
            @Schema(description = "Solo en los registros del paciente", example = "Después de caminar") String notas,
            @Schema(example = "PACIENTE") Origen origen,
            @Schema(description = "true si otro punto del mismo día lo reemplaza en la gráfica (gana la consulta)")
                    boolean oculto) {}
}
