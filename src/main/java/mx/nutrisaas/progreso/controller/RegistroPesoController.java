package mx.nutrisaas.progreso.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import mx.nutrisaas.progreso.dto.RegistroRequest;
import mx.nutrisaas.progreso.dto.RegistroResponse;
import mx.nutrisaas.progreso.service.RegistroPesoService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/paciente/registros")
@PreAuthorize("hasRole('PACIENTE')")
@Tag(name = "Progreso del paciente", description = "Registro de peso y medidas desde la app (HU-26)")
public class RegistroPesoController {

    private final RegistroPesoService servicio;

    public RegistroPesoController(RegistroPesoService servicio) {
        this.servicio = servicio;
    }

    @PutMapping("/{fecha}")
    @Operation(
            summary = "Crea o actualiza el registro de peso de un día",
            description = "A lo más un registro por día. La fecha (zona del consultorio) no puede ser futura ni anterior a 90 días.")
    public RegistroResponse guardar(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @Valid @RequestBody RegistroRequest solicitud) {
        return servicio.guardar(fecha, solicitud);
    }

    @DeleteMapping("/{fecha}")
    @Operation(summary = "Borra el registro propio de un día", description = "Responde 404 si ese día no tiene registro.")
    public ResponseEntity<Void> borrar(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        servicio.borrar(fecha);
        return ResponseEntity.noContent().build();
    }
}
