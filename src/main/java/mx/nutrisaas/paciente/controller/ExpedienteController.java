package mx.nutrisaas.paciente.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import mx.nutrisaas.paciente.dto.ExpedienteRequest;
import mx.nutrisaas.paciente.dto.ExpedienteResponse;
import mx.nutrisaas.paciente.service.ExpedienteService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pacientes/{pacienteId}/expediente")
@PreAuthorize("hasRole('NUTRIOLOGO')")
@Tag(name = "Expediente", description = "Antecedentes clínicos del paciente")
public class ExpedienteController {

    private final ExpedienteService servicio;

    public ExpedienteController(ExpedienteService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Consulta el expediente (queda registrado en la bitácora)")
    public ExpedienteResponse obtener(@PathVariable Long pacienteId) {
        return servicio.obtener(pacienteId);
    }

    @PutMapping
    @Operation(summary = "Actualiza los antecedentes, el nivel de actividad y el objetivo")
    public ExpedienteResponse actualizar(@PathVariable Long pacienteId, @Valid @RequestBody ExpedienteRequest solicitud) {
        return servicio.actualizar(pacienteId, solicitud);
    }
}
