package mx.nutrisaas.planes.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import mx.nutrisaas.planes.dto.CopiarDiaRequest;
import mx.nutrisaas.planes.dto.MenuRequest;
import mx.nutrisaas.planes.dto.MenuResponse;
import mx.nutrisaas.planes.service.MenuService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/planes/{id}")
@PreAuthorize("hasRole('NUTRIOLOGO')")
@Tag(name = "Menú del plan", description = "Alimentos por día y tiempo de comida, con contadores y avisos de alergias")
public class MenuController {

    private final MenuService servicio;

    public MenuController(MenuService servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/menu")
    @Operation(
            summary = "Menú del plan con contadores y avisos de alergias",
            description = "Por cada día y tiempo: alimentos con la porción ya multiplicada (2 eq de tortilla → «2 piezas»), "
                    + "equivalentes usados contra distribuidos por subgrupo y avisos orientativos de alergias e intolerancias "
                    + "(«revisa la etiqueta del alimento»).")
    public MenuResponse obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PutMapping("/menu")
    @Operation(
            summary = "Reemplaza el menú completo",
            description = "Suma los alimentos repetidos del mismo día y tiempo. 400 si el día (1–7), el tiempo, los equivalentes "
                    + "(múltiplos de 0.5) o el alimento (inexistente, de otro consultorio o desactivado) no son válidos; 409 si el plan está activo.")
    public MenuResponse reemplazar(@PathVariable Long id, @Valid @RequestBody MenuRequest solicitud) {
        return servicio.reemplazar(id, solicitud);
    }

    @PostMapping("/copiar-dia")
    @Operation(
            summary = "Copia un día a otros",
            description = "Reemplaza lo que los días de destino tuvieran. Ejemplo: copiar el lunes a martes–viernes.")
    public MenuResponse copiarDia(@PathVariable Long id, @Valid @RequestBody CopiarDiaRequest solicitud) {
        return servicio.copiarDia(id, solicitud);
    }
}
