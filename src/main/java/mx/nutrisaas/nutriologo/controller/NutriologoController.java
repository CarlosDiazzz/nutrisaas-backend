package mx.nutrisaas.nutriologo.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import mx.nutrisaas.nutriologo.dto.NutriologoRequest;
import mx.nutrisaas.nutriologo.dto.NutriologoResponse;
import mx.nutrisaas.nutriologo.dto.NutriologoResumenResponse;
import mx.nutrisaas.nutriologo.service.NutriologoService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/nutriologos")
@PreAuthorize("hasRole('NUTRIOLOGO')")
@Tag(name = "Nutriólogos", description = "Nutriólogos del consultorio y perfil profesional del usuario")
public class NutriologoController {

    private final NutriologoService servicio;

    public NutriologoController(NutriologoService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Lista los nutriólogos del consultorio (selector de la agenda)")
    public List<NutriologoResumenResponse> listar() {
        return servicio.listarDelConsultorio();
    }

    @GetMapping("/yo")
    @Operation(summary = "Consulta el perfil profesional del usuario autenticado")
    public NutriologoResponse obtenerYo() {
        return servicio.obtenerYo();
    }

    @PutMapping("/yo")
    @Operation(summary = "Actualiza nombre, apellidos, cédula y especialidad del usuario autenticado")
    public NutriologoResponse actualizarYo(@Valid @RequestBody NutriologoRequest solicitud) {
        return servicio.actualizarYo(solicitud);
    }
}
