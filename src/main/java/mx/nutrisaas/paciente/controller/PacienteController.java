package mx.nutrisaas.paciente.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import mx.nutrisaas.paciente.dto.PacienteCreacionRequest;
import mx.nutrisaas.paciente.dto.PacienteEdicionRequest;
import mx.nutrisaas.paciente.dto.PacienteResponse;
import mx.nutrisaas.paciente.dto.PacienteResumenResponse;
import mx.nutrisaas.paciente.service.EstadoPaciente;
import mx.nutrisaas.paciente.service.PacienteService;
import mx.nutrisaas.shared.dto.PaginaResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pacientes")
@Validated
@PreAuthorize("hasRole('NUTRIOLOGO')")
@Tag(name = "Pacientes", description = "Alta, búsqueda y edición de pacientes del consultorio")
public class PacienteController {

    private static final int TAMANO_MAXIMO = 50;

    private final PacienteService servicio;

    public PacienteController(PacienteService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(
            summary = "Lista y busca pacientes del consultorio",
            description = "Busca por nombre o apellidos (sin distinguir mayúsculas). "
                    + "`estado` filtra activos o dados de baja. Resultados paginados desde la página 0.")
    public PaginaResponse<PacienteResumenResponse> listar(
            @Parameter(description = "Texto a buscar en nombre y apellidos", example = "lopez")
                    @RequestParam(name = "q", defaultValue = "") String texto,
            @RequestParam(defaultValue = "ACTIVOS") EstadoPaciente estado,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "La página no puede ser negativa") int page,
            @RequestParam(defaultValue = "10")
                    @Min(value = 1, message = "El tamaño debe ser al menos 1")
                    @Max(value = TAMANO_MAXIMO, message = "El tamaño máximo es 50")
                    int size) {
        return servicio.listar(texto, estado, page, size);
    }

    @PostMapping
    @Operation(
            summary = "Da de alta un paciente",
            description = "Exige `consentimiento: true`. Crea el paciente, su expediente vacío y su consentimiento "
                    + "de privacidad en una sola transacción.")
    public ResponseEntity<PacienteResponse> crear(@Valid @RequestBody PacienteCreacionRequest solicitud) {
        PacienteResponse creado = servicio.crear(solicitud);
        return ResponseEntity.created(URI.create("/api/pacientes/" + creado.id())).body(creado);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta un paciente. Responde 404 si es de otro consultorio")
    public PacienteResponse obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edita los datos de un paciente")
    public PacienteResponse actualizar(@PathVariable Long id, @Valid @RequestBody PacienteEdicionRequest solicitud) {
        return servicio.actualizar(id, solicitud);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Da de baja un paciente (baja lógica: el historial se conserva)")
    public ResponseEntity<Void> darDeBaja(@PathVariable Long id) {
        servicio.darDeBaja(id);
        return ResponseEntity.noContent().build();
    }
}
