package mx.nutrisaas.agenda.service.impl;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import mx.nutrisaas.agenda.domain.Cita;
import mx.nutrisaas.agenda.domain.EstadoCita;
import mx.nutrisaas.agenda.dto.CambioDeEstado;
import mx.nutrisaas.agenda.dto.CitaReprogramarRequest;
import mx.nutrisaas.agenda.dto.CitaRequest;
import mx.nutrisaas.agenda.dto.CitaResponse;
import mx.nutrisaas.agenda.mapper.CitaMapper;
import mx.nutrisaas.agenda.repository.CitaRepository;
import mx.nutrisaas.agenda.service.AgendaService;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.nutriologo.service.NutriologoService;
import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.paciente.service.PacienteService;
import mx.nutrisaas.shared.concurrencia.ReintentoPorConflicto;
import mx.nutrisaas.shared.exception.ConflictoException;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.exception.ReglaDeNegocioException;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AgendaServiceImpl implements AgendaService {

    // La tabla limita la duración de una cita a 8 horas (CHECK) y el calendario no pide más de un trimestre.
    private static final Duration DURACION_MAXIMA = Duration.ofHours(8);
    private static final Duration RANGO_MAXIMO_DE_CONSULTA = Duration.ofDays(93);
    private static final long SIN_FILTRO = 0L;
    private static final long SIN_EXCLUSION = -1L;
    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final CitaRepository citas;
    private final PacienteService pacientes;
    private final NutriologoService nutriologos;
    private final ConsultorioService consultorios;
    private final CitaMapper mapper;
    private final TransactionTemplate transaccion;
    private final ReintentoPorConflicto reintento;

    public AgendaServiceImpl(
            CitaRepository citas,
            PacienteService pacientes,
            NutriologoService nutriologos,
            ConsultorioService consultorios,
            CitaMapper mapper,
            TransactionTemplate transaccion,
            ReintentoPorConflicto reintento) {
        this.citas = citas;
        this.pacientes = pacientes;
        this.nutriologos = nutriologos;
        this.consultorios = consultorios;
        this.mapper = mapper;
        this.transaccion = transaccion;
        this.reintento = reintento;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CitaResponse> listar(Instant desde, Instant hasta, Long nutriologoId, Long pacienteId) {
        validarRangoDeConsulta(desde, hasta);
        long filtroNutriologo = nutriologoId != null
                ? nutriologoId
                : (pacienteId != null ? SIN_FILTRO : TenantContext.usuarioIdActual());
        List<Cita> encontradas = citas.buscarEnRango(
                TenantContext.consultorioIdActual(),
                filtroNutriologo,
                pacienteId == null ? SIN_FILTRO : pacienteId,
                desde,
                hasta);
        Map<Long, String> nombres = pacientes.nombresCompletos(
                encontradas.stream().map(Cita::getPacienteId).distinct().toList());
        return encontradas.stream().map(cita -> mapper.aResponse(cita, nombres)).toList();
    }

    @Override
    public CitaResponse crear(CitaRequest solicitud) {
        // Dos citas simultáneas sobre la restricción de exclusión pueden provocar un deadlock en la base:
        // se repite toda la operación, con una transacción nueva en cada intento.
        return reintento.ejecutar(() -> transaccion.execute(estado -> crearEnTransaccion(solicitud)));
    }

    private CitaResponse crearEnTransaccion(CitaRequest solicitud) {
        Paciente paciente = pacientes.obtenerDelConsultorio(solicitud.pacienteId());
        if (!paciente.estaActivo()) {
            throw new ReglaDeNegocioException("El paciente está dado de baja; no se le pueden agendar citas.");
        }
        Long nutriologoId = solicitud.nutriologoId() != null ? solicitud.nutriologoId() : TenantContext.usuarioIdActual();
        nutriologos.obtenerDelConsultorio(nutriologoId);
        validarHorario(solicitud.inicio(), solicitud.fin());
        validarSinEmpalme(nutriologoId, solicitud.inicio(), solicitud.fin(), SIN_EXCLUSION);

        Cita cita = citas.saveAndFlush(new Cita(
                paciente.getConsultorioId(),
                paciente.getId(),
                nutriologoId,
                solicitud.inicio(),
                solicitud.fin(),
                limpiar(solicitud.motivo())));
        return mapper.aResponse(cita, paciente.nombreCompleto());
    }

    @Override
    public CitaResponse reprogramar(Long id, CitaReprogramarRequest solicitud) {
        return reintento.ejecutar(() -> transaccion.execute(estado -> reprogramarEnTransaccion(id, solicitud)));
    }

    private CitaResponse reprogramarEnTransaccion(Long id, CitaReprogramarRequest solicitud) {
        Cita cita = obtenerDelConsultorio(id);
        validarHorario(solicitud.inicio(), solicitud.fin());
        validarSinEmpalme(cita.getNutriologoId(), solicitud.inicio(), solicitud.fin(), cita.getId());
        cita.reprogramar(solicitud.inicio(), solicitud.fin());
        citas.flush();
        return aResponse(cita);
    }

    @Override
    @Transactional
    public CitaResponse cambiarEstado(Long id, CambioDeEstado estado) {
        Cita cita = obtenerDelConsultorio(id);
        cita.cambiarEstado(estado.aEstado());
        return aResponse(cita);
    }

    @Override
    @Transactional
    public void marcarAtendida(Long citaId, Long pacienteId) {
        Cita cita = obtenerDelConsultorio(citaId);
        if (!cita.getPacienteId().equals(pacienteId)) {
            throw new ReglaDeNegocioException("La cita no corresponde a este paciente.");
        }
        cita.cambiarEstado(EstadoCita.ATENDIDA);
    }

    @Override
    @Transactional(readOnly = true)
    public long contarRecordatoriosEnviados(Instant desde, Instant hasta) {
        return citas.countByConsultorioIdAndRecordatorioEnviadoEnGreaterThanEqualAndRecordatorioEnviadoEnLessThan(
                TenantContext.consultorioIdActual(), desde, hasta);
    }

    private Cita obtenerDelConsultorio(Long id) {
        return citas.findByIdAndConsultorioId(id, TenantContext.consultorioIdActual())
                .orElseThrow(() -> new RecursoNoEncontradoException("Cita no encontrada."));
    }

    private CitaResponse aResponse(Cita cita) {
        return mapper.aResponse(cita, pacientes.nombresCompletos(List.of(cita.getPacienteId())));
    }

    private static void validarRangoDeConsulta(Instant desde, Instant hasta) {
        if (!hasta.isAfter(desde)) {
            throw new ReglaDeNegocioException("El rango de fechas no es válido: 'hasta' debe ser posterior a 'desde'.");
        }
        if (Duration.between(desde, hasta).compareTo(RANGO_MAXIMO_DE_CONSULTA) > 0) {
            throw new ReglaDeNegocioException("El rango de fechas no puede pasar de 93 días.");
        }
    }

    private static void validarHorario(Instant inicio, Instant fin) {
        if (!fin.isAfter(inicio)) {
            throw new ReglaDeNegocioException("La hora de fin debe ser posterior a la hora de inicio.");
        }
        if (Duration.between(inicio, fin).compareTo(DURACION_MAXIMA) > 0) {
            throw new ReglaDeNegocioException("Una cita no puede durar más de 8 horas.");
        }
    }

    /** Mensaje claro para el caso común; dos peticiones simultáneas las detiene la restricción de la base. */
    private void validarSinEmpalme(Long nutriologoId, Instant inicio, Instant fin, Long excluirId) {
        List<Cita> empalmadas =
                citas.buscarEmpalmadas(TenantContext.consultorioIdActual(), nutriologoId, inicio, fin, excluirId);
        if (empalmadas.isEmpty()) {
            return;
        }
        Cita otra = empalmadas.get(0);
        ZoneId zona = consultorios.zonaHorariaActual();
        String paciente = pacientes.nombresCompletos(List.of(otra.getPacienteId())).get(otra.getPacienteId());
        throw new ConflictoException("El horario se empalma con la cita de " + paciente + " ("
                + FORMATO_HORA.withZone(zona).format(otra.getInicio()) + " – "
                + FORMATO_HORA.withZone(zona).format(otra.getFin()) + "). Elige otro horario.");
    }

    private static String limpiar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Cita> proximaDelPaciente(Long consultorioId, Long pacienteId, Instant ahora) {
        return citas.findFirstByConsultorioIdAndPacienteIdAndEstadoInAndFinAfterOrderByInicio(
                consultorioId, pacienteId, EnumSet.of(EstadoCita.PROGRAMADA, EstadoCita.CONFIRMADA), ahora);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Cita> ultimaDelPaciente(Long consultorioId, Long pacienteId) {
        return citas.findFirstByConsultorioIdAndPacienteIdAndEstadoNotOrderByInicioDesc(
                consultorioId, pacienteId, EstadoCita.CANCELADA);
    }
}
