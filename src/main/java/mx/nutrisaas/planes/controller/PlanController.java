package mx.nutrisaas.planes.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import mx.nutrisaas.planes.dto.ActivarPlanRequest;
import mx.nutrisaas.planes.dto.DistribucionRequest;
import mx.nutrisaas.planes.dto.DistribucionResponse;
import mx.nutrisaas.planes.dto.PlanCrearRequest;
import mx.nutrisaas.planes.dto.PlanRequerimientoRequest;
import mx.nutrisaas.planes.dto.PlanResponse;
import mx.nutrisaas.planes.dto.PlanResumenResponse;
import mx.nutrisaas.planes.service.PlanPdfService;
import mx.nutrisaas.planes.service.PlanService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasRole('NUTRIOLOGO')")
@Tag(name = "Planes de alimentación", description = "Requerimiento, distribución de equivalentes y activación")
public class PlanController {

    private final PlanService servicio;
    private final PlanPdfService pdf;

    public PlanController(PlanService servicio, PlanPdfService pdf) {
        this.servicio = servicio;
        this.pdf = pdf;
    }

    @GetMapping("/api/pacientes/{pacienteId}/planes")
    @Operation(summary = "Planes del paciente con su estado calculado")
    public List<PlanResumenResponse> listar(@PathVariable Long pacienteId) {
        return servicio.listarDelPaciente(pacienteId);
    }

    @PostMapping("/api/pacientes/{pacienteId}/planes")
    @Operation(
            summary = "Crea un borrador con el requerimiento calculado",
            description = "Usa la consulta más reciente (o `consultaId`). Responde 422 si el paciente no tiene mediciones y "
                    + "501 si se envía `plantillaId` (disponible con las plantillas).")
    public ResponseEntity<PlanResponse> crear(@PathVariable Long pacienteId, @Valid @RequestBody PlanCrearRequest solicitud) {
        PlanResponse creado = servicio.crear(pacienteId, solicitud);
        return ResponseEntity.created(URI.create("/api/planes/" + creado.id())).body(creado);
    }

    @GetMapping("/api/planes/{id}")
    @Operation(summary = "Requerimiento y estado del plan")
    public PlanResponse obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PutMapping("/api/planes/{id}")
    @Operation(summary = "Actualiza el requerimiento", description = "409 si el plan ya está activo.")
    public PlanResponse actualizarRequerimiento(@PathVariable Long id, @Valid @RequestBody PlanRequerimientoRequest solicitud) {
        return servicio.actualizarRequerimiento(id, solicitud);
    }

    @GetMapping("/api/planes/{id}/distribucion")
    @Operation(summary = "Cuadrícula de equivalentes con totales y adecuación")
    public DistribucionResponse obtenerDistribucion(@PathVariable Long id) {
        return servicio.obtenerDistribucion(id);
    }

    @PutMapping("/api/planes/{id}/distribucion")
    @Operation(
            summary = "Reemplaza la cuadrícula completa",
            description = "Las celdas en 0 no se guardan; los equivalentes son múltiplos de 0.5 (400 si no). "
                    + "409 si el plan ya está activo.")
    public DistribucionResponse reemplazarDistribucion(@PathVariable Long id, @Valid @RequestBody DistribucionRequest solicitud) {
        return servicio.reemplazarDistribucion(id, solicitud);
    }

    @PostMapping("/api/planes/{id}/activar")
    @Operation(
            summary = "Activa el plan desde una fecha",
            description = "En la misma transacción cierra el plan que regía (hasta el día anterior). 409 si el plan ya está "
                    + "activo, si otro plan empieza ese día o después, o si dos activaciones compiten.")
    public PlanResponse activar(@PathVariable Long id, @Valid @RequestBody ActivarPlanRequest solicitud) {
        return servicio.activar(id, solicitud.desde());
    }

    @GetMapping(value = "/api/planes/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(
            summary = "Descarga el plan en PDF",
            description = "Tamaño carta: consultorio, nutriólogo y cédula, paciente, energía, equivalentes por tiempo y menú "
                    + "de los días con alimentos. Responde `Content-Disposition: attachment; filename=\"plan-<apellido>-<aaaa-mm-dd>.pdf\"`. "
                    + "Un plan de otro consultorio responde 404; la descarga queda en la bitácora.")
    public ResponseEntity<byte[]> descargarPdf(@PathVariable Long id) {
        PlanPdfService.Descarga descarga = pdf.generar(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(descarga.nombreArchivo()).build().toString())
                // Datos de salud: el navegador y los intermediarios no deben guardar copia.
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(MediaType.APPLICATION_PDF)
                .body(descarga.contenido());
    }
}
