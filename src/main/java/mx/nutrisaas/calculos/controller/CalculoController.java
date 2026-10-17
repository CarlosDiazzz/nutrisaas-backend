package mx.nutrisaas.calculos.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import mx.nutrisaas.calculos.dto.RequerimientoRequest;
import mx.nutrisaas.calculos.dto.RequerimientoResponse;
import mx.nutrisaas.calculos.service.CalculoRequerimientoService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/calculos")
@PreAuthorize("hasRole('NUTRIOLOGO')")
@Tag(name = "Cálculos nutricionales", description = "IMC, gasto energético y macronutrientes (vista previa, sin guardar)")
public class CalculoController {

    private final CalculoRequerimientoService servicio;

    public CalculoController(CalculoRequerimientoService servicio) {
        this.servicio = servicio;
    }

    @PostMapping("/requerimiento")
    @Operation(
            summary = "Calcula el requerimiento de un paciente (no guarda nada)",
            description = """
                    Ejemplo, Ana López Ruiz (mujer, 31 años, 68.5 kg, 162.0 cm, sedentaria):
                    IMC 26.1 (Preobesidad); GEB Mifflin-St Jeor 1,381.5, Harris-Benedict revisada 1,448.7 y Harris-Benedict 1,464.9 kcal;
                    GET con factor 1.55 = 2,141.3 kcal. Con kcalObjetivo 1600, proteinaPct 20 y lipidosPct 30: hidratos 50 %,
                    80.0 g de proteínas, 53.3 g de lípidos y 200.0 g de hidratos; diferenciaKcal = 1600 − 2141.3 = −541.3.
                    Sin consultaId usa la consulta más reciente; si el paciente no tiene consultas responde 422.
                    Un paciente de otro consultorio responde 404. Porcentajes que suman 100 o más, kcal fuera de 600–6000
                    o factor fuera de 1.00–2.50 responden 400; un macronutriente fuera del rango de referencia solo da avisos.""")
    public RequerimientoResponse calcular(@Valid @RequestBody RequerimientoRequest solicitud) {
        return servicio.calcular(solicitud);
    }
}
