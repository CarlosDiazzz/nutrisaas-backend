package mx.nutrisaas.progreso.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import mx.nutrisaas.progreso.dto.ProgresoResponse;
import mx.nutrisaas.progreso.dto.RangoProgreso;
import mx.nutrisaas.progreso.service.ProgresoService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pacientes/{pacienteId}/progreso")
@PreAuthorize("hasRole('NUTRIOLOGO')")
@Tag(name = "Progreso del paciente", description = "Serie de peso para la pestaña Progreso del expediente (HU-27)")
public class ProgresoNutriologoController {

    private final ProgresoService servicio;

    public ProgresoNutriologoController(ProgresoService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(
            summary = "Serie de peso de un paciente del consultorio",
            description = "La misma serie que ve el paciente en la app. Un paciente de otro consultorio responde 404.")
    public ProgresoResponse obtener(@PathVariable Long pacienteId, @RequestParam(defaultValue = "TODO") RangoProgreso rango) {
        return servicio.deUnPaciente(pacienteId, rango);
    }
}
