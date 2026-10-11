package mx.nutrisaas.inicio.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import mx.nutrisaas.inicio.dto.InicioResumenResponse;
import mx.nutrisaas.inicio.service.InicioService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/inicio")
@PreAuthorize("hasRole('NUTRIOLOGO')")
@Tag(name = "Inicio", description = "Resumen de la pantalla de inicio")
public class InicioController {

    private final InicioService servicio;

    public InicioController(InicioService servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/resumen")
    @Operation(
            summary = "Indicadores y citas del día",
            description = "Citas de hoy, pacientes activos, consultas del mes y recordatorios enviados hoy, "
                    + "más la lista de citas de hoy del nutriólogo. El día se calcula en la zona horaria del consultorio.")
    public InicioResumenResponse obtenerResumen() {
        return servicio.obtenerResumen();
    }
}
