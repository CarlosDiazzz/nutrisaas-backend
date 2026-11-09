package mx.nutrisaas.progreso.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import mx.nutrisaas.consulta.service.ConsultaService;
import mx.nutrisaas.progreso.dto.PesoRegistrado;
import mx.nutrisaas.progreso.dto.PesoRegistrado.Origen;
import mx.nutrisaas.progreso.dto.ProgresoResponse;
import mx.nutrisaas.progreso.dto.ProgresoResponse.Punto;
import mx.nutrisaas.progreso.dto.ProgresoResponse.Resumen;
import mx.nutrisaas.progreso.dto.RangoProgreso;
import mx.nutrisaas.progreso.domain.RegistroProgreso;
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

    @Override
    @Transactional(readOnly = true)
    public ProgresoResponse obtener(Long consultorioId, Long pacienteId, ZoneId zona, LocalDate hoy, RangoProgreso rango) {
        LocalDate desde = rango == RangoProgreso.TODO ? null : hoy.minusMonths(rango.meses());
        List<Candidato> candidatos = new ArrayList<>();
        consultas.historialDelPaciente(consultorioId, pacienteId).forEach(consulta -> candidatos.add(new Candidato(
                consulta.getFecha().atZone(zona).toLocalDate(),
                consulta.getFecha().toEpochMilli(),
                consulta.getMedicion().getPesoKg(),
                consulta.getMedicion().getCinturaCm(),
                null,
                Origen.CONSULTA)));
        for (RegistroProgreso registro : registros.findByPacienteIdAndConsultorioIdOrderByFechaAsc(pacienteId, consultorioId)) {
            candidatos.add(new Candidato(
                    registro.getFecha(), 0, registro.getPesoKg(), registro.getCinturaCm(), registro.getNotas(), Origen.PACIENTE));
        }
        List<Candidato> delRango = candidatos.stream()
                .filter(c -> (desde == null || !c.fecha().isBefore(desde)) && !c.fecha().isAfter(hoy))
                .toList();
        List<Punto> puntos = aPuntos(delRango);
        return new ProgresoResponse(rango, desde, resumen(puntos), puntos);
    }

    /** Un punto de la serie antes de decidir cuál gana cuando comparten día. */
    private record Candidato(
            LocalDate fecha, long instante, BigDecimal pesoKg, BigDecimal cinturaCm, String notas, Origen origen) {}

    /** Por día, la consulta más reciente (o, sin consultas, el registro del paciente) es visible y el resto va oculto. */
    private static List<Punto> aPuntos(List<Candidato> candidatos) {
        Map<LocalDate, Candidato> ganadores = new HashMap<>();
        for (Candidato candidato : candidatos) {
            ganadores.merge(candidato.fecha(), candidato, ProgresoPacienteServiceImpl::gana);
        }
        return candidatos.stream()
                .sorted(Comparator.comparing(Candidato::fecha).thenComparing(Candidato::instante))
                .map(c -> new Punto(c.fecha(), c.pesoKg(), c.cinturaCm(), c.notas(), c.origen(), ganadores.get(c.fecha()) != c))
                .toList();
    }

    private static Candidato gana(Candidato a, Candidato b) {
        if (a.origen() != b.origen()) {
            return a.origen() == Origen.CONSULTA ? a : b;
        }
        return a.instante() >= b.instante() ? a : b;
    }

    private static Resumen resumen(List<Punto> puntos) {
        List<Punto> visibles = puntos.stream().filter(p -> !p.oculto()).toList();
        if (visibles.isEmpty()) {
            return null;
        }
        BigDecimal inicio = visibles.get(0).pesoKg();
        BigDecimal actual = visibles.get(visibles.size() - 1).pesoKg();
        return new Resumen(inicio, actual, actual.subtract(inicio).setScale(1, RoundingMode.HALF_UP), visibles.size());
    }
}
