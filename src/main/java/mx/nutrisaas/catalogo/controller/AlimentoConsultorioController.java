package mx.nutrisaas.catalogo.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import mx.nutrisaas.catalogo.dto.AlimentoRequest;
import mx.nutrisaas.catalogo.dto.AlimentoResponse;
import mx.nutrisaas.catalogo.service.AlimentoConsultorioService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/catalogo/alimentos")
@PreAuthorize("hasRole('NUTRIOLOGO')")
@Tag(name = "Alimentos del consultorio", description = "Importar de bases abiertas o capturar alimentos propios")
public class AlimentoConsultorioController {

    private final AlimentoConsultorioService servicio;

    public AlimentoConsultorioController(AlimentoConsultorioService servicio) {
        this.servicio = servicio;
    }

    @PostMapping
    @Operation(
            summary = "Importa o crea un alimento del consultorio",
            description = "409 si el consultorio ya importó ese alimento externo.")
    public ResponseEntity<AlimentoResponse> crear(@Valid @RequestBody AlimentoRequest solicitud) {
        AlimentoResponse creado = servicio.crear(solicitud);
        return ResponseEntity.created(URI.create("/api/catalogo/alimentos/" + creado.id())).body(creado);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edita un alimento del consultorio", description = "Uno de otro consultorio responde 404; uno del SMAE, 422.")
    public AlimentoResponse actualizar(@PathVariable Long id, @Valid @RequestBody AlimentoRequest solicitud) {
        return servicio.actualizar(id, solicitud);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Elimina un alimento del consultorio", description = "Si un menú ya lo usa, solo se desactiva.")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        servicio.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
