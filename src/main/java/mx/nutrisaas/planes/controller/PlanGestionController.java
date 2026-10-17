package mx.nutrisaas.planes.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import mx.nutrisaas.planes.domain.TipoPlan;
import mx.nutrisaas.planes.dto.DuplicarPlanRequest;
import mx.nutrisaas.planes.dto.PlanListadoResponse;
import mx.nutrisaas.planes.dto.PlanResponse;
import mx.nutrisaas.planes.dto.PlantillaCrearRequest;
import mx.nutrisaas.planes.service.PlanGestionService;
import mx.nutrisaas.shared.dto.PaginaResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/planes")
@Validated
@PreAuthorize("hasRole('NUTRIOLOGO')")
@Tag(name = "Plantillas y planes", description = "Listado del consultorio, plantillas, duplicado y borrado")
public class PlanGestionController {

    private static final int TAMANO_MAXIMO = 50;

    private final PlanGestionService servicio;

    public PlanGestionController(PlanGestionService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(
            summary = "Planes del consultorio",
            description = "`tipo=PLANTILLA` lista las plantillas (de todo el consultorio); `tipo=PACIENTE`, los planes de todos "
                    + "los pacientes con su estado. `q` busca por nombre. Paginación desde la página 0.")
    public PaginaResponse<PlanListadoResponse> listar(
            @Parameter(description = "PLANTILLA o PACIENTE") @RequestParam TipoPlan tipo,
            @RequestParam(name = "q", defaultValue = "") String texto,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "La página no puede ser negativa") int page,
            @RequestParam(defaultValue = "20")
                    @Min(value = 1, message = "El tamaño debe ser al menos 1")
                    @Max(value = TAMANO_MAXIMO, message = "El tamaño máximo es 50")
                    int size) {
        return servicio.listar(tipo, texto, page, size);
    }

    @PostMapping("/plantillas")
    @Operation(summary = "Crea una plantilla vacía", description = "Nace con 2,000 kcal, proteínas 20 % y lípidos 30 %; el autor es quien la crea.")
    public ResponseEntity<PlanResponse> crearPlantilla(@Valid @RequestBody PlantillaCrearRequest solicitud) {
        PlanResponse creada = servicio.crearPlantilla(solicitud.nombre());
        return ResponseEntity.created(URI.create("/api/planes/" + creada.id())).body(creada);
    }

    @PostMapping("/{id}/duplicar")
    @Operation(
            summary = "Duplica un plan",
            description = "`{\"comoPlantilla\": true}` guarda una plantilla del consultorio; `{\"pacienteId\": 15}` crea un borrador "
                    + "para ese paciente (fórmula y factor del paciente, consulta más reciente). Copia energía, porcentajes, "
                    + "distribución y menú.")
    public ResponseEntity<PlanResponse> duplicar(@PathVariable Long id, @Valid @RequestBody DuplicarPlanRequest solicitud) {
        PlanResponse copia = servicio.duplicar(id, solicitud);
        return ResponseEntity.created(URI.create("/api/planes/" + copia.id())).body(copia);
    }

    @DeleteMapping("/{id}")
    @Operation(
            summary = "Elimina una plantilla o un borrador",
            description = "Una plantilla solo la elimina su autor (403 a los demás). Un plan activado, programado o finalizado responde 409: nada clínico se borra.")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        servicio.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
