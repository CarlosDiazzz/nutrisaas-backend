package mx.nutrisaas.agenda.mapper;

import java.util.Map;
import mx.nutrisaas.agenda.domain.Cita;
import mx.nutrisaas.agenda.dto.CitaResponse;
import org.springframework.stereotype.Component;

@Component
public class CitaMapper {

    public CitaResponse aResponse(Cita cita, String pacienteNombre) {
        return new CitaResponse(
                cita.getId(),
                cita.getPacienteId(),
                pacienteNombre,
                cita.getNutriologoId(),
                cita.getInicio(),
                cita.getFin(),
                cita.getEstado(),
                cita.getMotivo(),
                cita.getRecordatorioEnviadoEn() != null);
    }

    public CitaResponse aResponse(Cita cita, Map<Long, String> nombresPorPaciente) {
        return aResponse(cita, nombresPorPaciente.get(cita.getPacienteId()));
    }
}
