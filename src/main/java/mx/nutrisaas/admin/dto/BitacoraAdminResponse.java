package mx.nutrisaas.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Acción de administración (ADMIN_*) o solicitud de cambio de plan")
public record BitacoraAdminResponse(
        Instant fecha,
        @Schema(example = "ADMIN_REGISTRAR_PAGO") String accion,
        @Schema(description = "null en acciones sin consultorio, como ADMIN_LOGIN") Long consultorioId,
        String consultorio,
        @Schema(description = "Quién la hizo; vacío en las solicitudes de un nutriólogo") String administrador,
        @Schema(example = "Profesional · 1 mes · $499.00 · TRANSFERENCIA") String detalle,
        @Schema(example = "EXITO") String resultado) {}
