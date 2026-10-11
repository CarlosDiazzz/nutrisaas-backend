package mx.nutrisaas.consulta.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import mx.nutrisaas.consulta.dto.ConsultaRequest;
import mx.nutrisaas.consulta.dto.ConsultaResponse;
import mx.nutrisaas.consulta.service.ConsultaService;
import mx.nutrisaas.shared.dto.PaginaResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pacientes/{pacienteId}/consultas")
@Validated
@PreAuthorize("hasRole('NUTRIOLOGO')")
@Tag(name = "Consultas", description = "Consultas y mediciones de un paciente")
public class ConsultaController {

    private static final int TAMANO_MAXIMO = 50;

    private final ConsultaService servicio;

    public ConsultaController(ConsultaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(
            summary = "Historial de consultas del paciente, de la más reciente a la más antigua",
            description = "Cada medición incluye el IMC y su clasificación, calculados por el servidor.")
    public PaginaResponse<ConsultaResponse> listar(
            @PathVariable Long pacienteId,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "La página no puede ser negativa") int page,
            @RequestParam(defaultValue = "10")
                    @Min(value = 1, message = "El tamaño debe ser al menos 1")
                    @Max(value = TAMANO_MAXIMO, message = "El tamaño máximo es 50")
                    int size) {
        return servicio.listar(pacienteId, page, size);
    }

    @PostMapping
    @Operation(
            summary = "Registra una consulta con su medición",
            description = "Responde 404 si el paciente es de otro consultorio y 422 si está dado de baja.")
    public ResponseEntity<ConsultaResponse> registrar(
            @PathVariable Long pacienteId, @Valid @RequestBody ConsultaRequest solicitud) {
        ConsultaResponse creada = servicio.registrar(pacienteId, solicitud);
        return ResponseEntity.created(URI.create("/api/pacientes/" + pacienteId + "/consultas/" + creada.id()))
                .body(creada);
    }
}
