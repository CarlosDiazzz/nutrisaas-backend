package mx.nutrisaas.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Métricas del panel de la plataforma. Todas son cifras agregadas: el administrador no ve datos clínicos.")
public record ResumenAdminResponse(
        Consultorios consultorios,
        @Schema(description = "Suma del precio pactado de los periodos vigentes pagados de consultorios activos", example = "1697.00")
                BigDecimal ingresoMensualRecurrente,
        PorVencer porVencer,
        @Schema(description = "Consultorios suspendidos o con la suscripción vencida (sin acceso de escritura)", example = "2")
                long suspendidosOVencidos,
        Uso uso,
        @Schema(description = "Los 5 que más urgen (por vencer, vencidos y suspendidos), ordenados por la fecha en que vencen")
                List<ConsultorioAdminResumen> requierenAtencion,
        @Schema(description = "Cuántos requieren atención en total (para «Ver todos»)", example = "4") long totalRequierenAtencion) {

    @Schema(description = "Consultorios con un periodo vigente y estado ACTIVO")
    public record Consultorios(
            @Schema(example = "4") long activos,
            @Schema(example = "3") long deDePago,
            @Schema(example = "1") long enPrueba) {}

    @Schema(description = "Faltan 7 días o menos para vencer")
    public record PorVencer(
            @Schema(example = "2") long total,
            @Schema(description = "De ellos, cuántos están en periodo de prueba", example = "1") long enPrueba) {}

    public record Uso(
            @Schema(example = "21") long nutriologos,
            @Schema(example = "1342") long pacientesActivos,
            @Schema(example = "618") long pacientesConAppMovil,
            @Schema(example = "904") long planesVigentes,
            @Schema(example = "412") long citasEstaSemana) {}
}
