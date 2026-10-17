package mx.nutrisaas.consultorio.mapper;

import mx.nutrisaas.consultorio.domain.Consultorio;
import mx.nutrisaas.consultorio.domain.HorarioAtencion;
import mx.nutrisaas.consultorio.dto.ConsultorioResponse;
import mx.nutrisaas.consultorio.dto.HorarioResponse;
import org.springframework.stereotype.Component;

@Component
public class ConsultorioMapper {

    public ConsultorioResponse aResponse(Consultorio consultorio) {
        return new ConsultorioResponse(
                consultorio.getId(),
                consultorio.getNombre(),
                consultorio.getTelefono(),
                consultorio.getDireccion(),
                consultorio.getZonaHoraria());
    }

    public HorarioResponse aResponse(HorarioAtencion horario) {
        return new HorarioResponse(horario.getDiaSemana(), horario.getHoraInicio(), horario.getHoraFin());
    }
}
