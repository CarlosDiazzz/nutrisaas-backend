package mx.nutrisaas.progreso.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import mx.nutrisaas.progreso.dto.ProgresoResponse;
import mx.nutrisaas.progreso.dto.RangoProgreso;
import mx.nutrisaas.progreso.service.ProgresoService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/paciente/progreso")
@PreAuthorize("hasRole('PACIENTE')")
@Tag(name = "Progreso del paciente", description = "Serie de peso para la gráfica de la app (HU-27)")
public class ProgresoPacienteController {

    private final ProgresoService servicio;

    public ProgresoPacienteController(ProgresoService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(
            summary = "Serie de peso propia con su cambio",
            description = "Une las mediciones de las consultas y los registros del paciente. `rango`: MES, TRIMESTRE o TODO, "
                    + "contado desde hoy en la zona del consultorio. Un registro y una consulta del mismo día: gana la consulta.")
    public ProgresoResponse obtener(@RequestParam(defaultValue = "TODO") RangoProgreso rango) {
        return servicio.delPacienteAutenticado(rango);
    }
}
