package mx.nutrisaas.paciente.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import mx.nutrisaas.paciente.dto.AlergiaRequest;
import mx.nutrisaas.paciente.dto.AlergiaResponse;
import mx.nutrisaas.paciente.service.AlergiaService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pacientes/{pacienteId}/alergias")
@PreAuthorize("hasRole('NUTRIOLOGO')")
@Tag(name = "Alergias", description = "Alergias e intolerancias del paciente")
public class AlergiaController {

    private final AlergiaService servicio;

    public AlergiaController(AlergiaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Lista las alergias e intolerancias del paciente")
    public List<AlergiaResponse> listar(@PathVariable Long pacienteId) {
        return servicio.listar(pacienteId);
    }

    @PostMapping
    @Operation(summary = "Agrega una alergia o intolerancia", description = "Responde 409 si la sustancia ya está registrada.")
    public ResponseEntity<AlergiaResponse> agregar(
            @PathVariable Long pacienteId, @Valid @RequestBody AlergiaRequest solicitud) {
        AlergiaResponse creada = servicio.agregar(pacienteId, solicitud);
        return ResponseEntity.created(URI.create("/api/pacientes/" + pacienteId + "/alergias/" + creada.id()))
                .body(creada);
    }

    @DeleteMapping("/{alergiaId}")
    @Operation(summary = "Quita una alergia o intolerancia")
    public ResponseEntity<Void> quitar(@PathVariable Long pacienteId, @PathVariable Long alergiaId) {
        servicio.quitar(pacienteId, alergiaId);
        return ResponseEntity.noContent().build();
    }
}
