package mx.nutrisaas.consultorio.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import mx.nutrisaas.consultorio.dto.ConsultorioRequest;
import mx.nutrisaas.consultorio.dto.ConsultorioResponse;
import mx.nutrisaas.consultorio.dto.HorarioRequest;
import mx.nutrisaas.consultorio.dto.HorarioResponse;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/consultorio")
@Validated
@PreAuthorize("hasRole('NUTRIOLOGO')")
@Tag(name = "Consultorio", description = "Datos y horario de atención del consultorio del usuario")
public class ConsultorioController {

    private final ConsultorioService servicio;

    public ConsultorioController(ConsultorioService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Consulta los datos del consultorio del usuario autenticado")
    public ConsultorioResponse obtener() {
        return servicio.obtenerActual();
    }

    @PutMapping
    @Operation(summary = "Actualiza nombre, teléfono, dirección y zona horaria del consultorio")
    public ConsultorioResponse actualizar(@Valid @RequestBody ConsultorioRequest solicitud) {
        return servicio.actualizar(solicitud);
    }

    @GetMapping("/horarios")
    @Operation(summary = "Lista los bloques de atención, ordenados por día y hora")
    public List<HorarioResponse> listarHorarios() {
        return servicio.listarHorarios();
    }

    @PutMapping("/horarios")
    @Operation(
            summary = "Reemplaza la lista completa de bloques de atención",
            description = "Responde 409 si dos bloques del mismo día se traslapan.")
    public List<HorarioResponse> reemplazarHorarios(@RequestBody List<@Valid HorarioRequest> bloques) {
        return servicio.reemplazarHorarios(bloques);
    }
}
