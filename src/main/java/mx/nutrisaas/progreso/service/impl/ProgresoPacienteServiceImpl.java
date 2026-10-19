package mx.nutrisaas.progreso.service.impl;

import java.time.ZoneId;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Stream;
import mx.nutrisaas.consulta.service.ConsultaService;
import mx.nutrisaas.progreso.dto.PesoRegistrado;
import mx.nutrisaas.progreso.dto.PesoRegistrado.Origen;
import mx.nutrisaas.progreso.repository.RegistroProgresoRepository;
import mx.nutrisaas.progreso.service.ProgresoPacienteService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProgresoPacienteServiceImpl implements ProgresoPacienteService {

    private final ConsultaService consultas;
    private final RegistroProgresoRepository registros;

    public ProgresoPacienteServiceImpl(ConsultaService consultas, RegistroProgresoRepository registros) {
        this.consultas = consultas;
        this.registros = registros;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PesoRegistrado> ultimoPeso(Long consultorioId, Long pacienteId, ZoneId zona) {
        Optional<PesoRegistrado> deConsulta = consultas.ultimaDelPaciente(consultorioId, pacienteId)
                .map(c -> new PesoRegistrado(
                        c.getMedicion().getPesoKg(), c.getFecha().atZone(zona).toLocalDate(), Origen.CONSULTA));
        Optional<PesoRegistrado> delPaciente = registros
                .findFirstByPacienteIdAndConsultorioIdOrderByFechaDesc(pacienteId, consultorioId)
                .map(r -> new PesoRegistrado(r.getPesoKg(), r.getFecha(), Origen.PACIENTE));
        // Un empate de fecha lo gana el registro del paciente: Origen.PACIENTE va después de CONSULTA en el enum.
        return Stream.concat(deConsulta.stream(), delPaciente.stream())
                .max(Comparator.comparing(PesoRegistrado::fecha).thenComparing(PesoRegistrado::origen));
    }
}
