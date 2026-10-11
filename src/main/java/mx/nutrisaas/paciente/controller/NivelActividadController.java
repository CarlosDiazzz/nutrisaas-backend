package mx.nutrisaas.paciente.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import mx.nutrisaas.paciente.dto.NivelActividadResponse;
import mx.nutrisaas.paciente.service.NivelActividadService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/niveles-actividad")
@PreAuthorize("hasRole('NUTRIOLOGO')")
@Tag(name = "Catálogos", description = "Catálogos de apoyo")
public class NivelActividadController {

    private final NivelActividadService servicio;

    public NivelActividadController(NivelActividadService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Lista los niveles de actividad física, del menor al mayor")
    public List<NivelActividadResponse> listar() {
        return servicio.listar();
    }
}
