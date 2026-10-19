package mx.nutrisaas.apppaciente.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import mx.nutrisaas.apppaciente.dto.InicioPacienteResponse;
import mx.nutrisaas.apppaciente.dto.YoResponse;
import mx.nutrisaas.apppaciente.service.InicioPacienteService;
import mx.nutrisaas.apppaciente.service.PerfilPacienteService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Rutas de la app móvil. El paciente sale del JWT: ninguna ruta recibe su identificador. */
@RestController
@RequestMapping("/api/paciente")
@PreAuthorize("hasRole('PACIENTE')")
@Tag(name = "App del paciente", description = "Perfil y pantalla de inicio de la aplicación móvil (HU-24)")
public class PacienteAppController {

    private final PerfilPacienteService perfil;
    private final InicioPacienteService inicio;

    public PacienteAppController(PerfilPacienteService perfil, InicioPacienteService inicio) {
        this.perfil = perfil;
        this.inicio = inicio;
    }

    @GetMapping("/yo")
    @Operation(
            summary = "Datos del paciente, su nutriólogo, su consultorio y su consentimiento",
            description = "El consultorio incluye su zona horaria: la app muestra las fechas en ella, no en la del teléfono.")
    public YoResponse obtenerYo() {
        return perfil.obtenerYo();
    }

    @GetMapping("/inicio")
    @Operation(
            summary = "Resumen de la pantalla principal",
            description = "Próxima cita (programada o confirmada), menú de hoy con kcal por tiempo, último peso "
                    + "(de consulta o del paciente) y avisos sin leer. «Hoy» se calcula en la zona del consultorio.")
    public InicioPacienteResponse obtenerInicio() {
        return inicio.obtenerInicio();
    }
}
