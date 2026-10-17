package mx.nutrisaas.paciente.mapper;

import java.time.LocalDate;
import mx.nutrisaas.paciente.domain.AlergiaPaciente;
import mx.nutrisaas.paciente.domain.Expediente;
import mx.nutrisaas.paciente.domain.NivelActividad;
import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.paciente.dto.AlergiaResponse;
import mx.nutrisaas.paciente.dto.ExpedienteResponse;
import mx.nutrisaas.paciente.dto.NivelActividadResponse;
import mx.nutrisaas.paciente.dto.PacienteResponse;
import mx.nutrisaas.paciente.dto.PacienteResumenResponse;
import mx.nutrisaas.paciente.repository.PacienteListado;
import org.springframework.stereotype.Component;

@Component
public class PacienteMapper {

    public PacienteResponse aResponse(Paciente paciente, LocalDate hoy) {
        return new PacienteResponse(
                paciente.getId(),
                paciente.getNombre(),
                paciente.getPrimerApellido(),
                paciente.getSegundoApellido(),
                paciente.nombreCompleto(),
                paciente.getFechaNacimiento(),
                paciente.edadAl(hoy),
                paciente.getSexo(),
                paciente.getTelefono(),
                paciente.getEmailContacto(),
                paciente.estaActivo(),
                paciente.getFechaBaja());
    }

    public PacienteResumenResponse aResumen(PacienteListado listado, LocalDate hoy) {
        return new PacienteResumenResponse(
                listado.id(),
                listado.nombreCompleto(),
                java.time.Period.between(listado.fechaNacimiento(), hoy).getYears(),
                listado.sexo(),
                listado.telefono(),
                listado.ultimaConsulta(),
                listado.estaActivo());
    }

    public ExpedienteResponse aResponse(Expediente expediente, NivelActividad nivel) {
        return new ExpedienteResponse(
                expediente.getAntecedentesHeredofamiliares(),
                expediente.getAntecedentesPatologicos(),
                expediente.getMedicamentos(),
                expediente.getHabitosAlimentarios(),
                expediente.getNivelActividad(),
                nivel == null ? null : nivel.getDescripcion(),
                expediente.getObjetivo());
    }

    public AlergiaResponse aResponse(AlergiaPaciente alergia) {
        return new AlergiaResponse(
                alergia.getId(), alergia.getSustancia(), alergia.getTipo(), alergia.getObservaciones());
    }

    public NivelActividadResponse aResponse(NivelActividad nivel) {
        return new NivelActividadResponse(nivel.getCodigo(), nivel.getDescripcion(), nivel.getFactorSugerido());
    }
}
