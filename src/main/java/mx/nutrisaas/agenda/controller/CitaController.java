package mx.nutrisaas.agenda.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import mx.nutrisaas.agenda.dto.CambioDeEstadoRequest;
import mx.nutrisaas.agenda.dto.CitaReprogramarRequest;
import mx.nutrisaas.agenda.dto.CitaRequest;
import mx.nutrisaas.agenda.dto.CitaResponse;
import mx.nutrisaas.agenda.service.AgendaService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/citas")
@PreAuthorize("hasRole('NUTRIOLOGO')")
@Tag(name = "Agenda", description = "Citas de los nutriólogos del consultorio")
public class CitaController {

    private final AgendaService servicio;

    public CitaController(AgendaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(
            summary = "Lista las citas de un rango de fechas",
            description = "Por defecto, las del nutriólogo autenticado. Con `pacienteId` y sin `nutriologoId`, "
                    + "las de todos los nutriólogos. El rango máximo es de 93 días. Las horas van en UTC.")
    public List<CitaResponse> listar(
            @Parameter(description = "Inicio del rango (UTC)", example = "2027-02-15T06:00:00Z") @RequestParam Instant desde,
            @Parameter(description = "Fin del rango, exclusivo (UTC)", example = "2027-02-20T06:00:00Z") @RequestParam Instant hasta,
            @RequestParam(required = false) Long nutriologoId,
            @RequestParam(required = false) Long pacienteId) {
        return servicio.listar(desde, hasta, nutriologoId, pacienteId);
    }

    @PostMapping
    @Operation(
            summary = "Agenda una cita",
            description = "Responde 409 con el nombre del paciente y el horario con el que se empalma "
                    + "cuando el nutriólogo ya tiene una cita vigente en ese horario.")
    public ResponseEntity<CitaResponse> crear(@Valid @RequestBody CitaRequest solicitud) {
        CitaResponse creada = servicio.crear(solicitud);
        return ResponseEntity.created(URI.create("/api/citas/" + creada.id())).body(creada);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Reprograma una cita", description = "Solo cambian inicio y fin; se reinicia el recordatorio.")
    public CitaResponse reprogramar(@PathVariable Long id, @Valid @RequestBody CitaReprogramarRequest solicitud) {
        return servicio.reprogramar(id, solicitud);
    }

    @PatchMapping("/{id}/estado")
    @Operation(
            summary = "Cambia el estado de una cita",
            description = "PROGRAMADA → CONFIRMADA, CANCELADA o NO_ASISTIO; CONFIRMADA → CANCELADA o NO_ASISTIO. "
                    + "Cualquier otra transición responde 409. ATENDIDA se asigna al guardar la consulta de la cita.")
    public CitaResponse cambiarEstado(@PathVariable Long id, @Valid @RequestBody CambioDeEstadoRequest solicitud) {
        return servicio.cambiarEstado(id, solicitud.estado());
    }
}
