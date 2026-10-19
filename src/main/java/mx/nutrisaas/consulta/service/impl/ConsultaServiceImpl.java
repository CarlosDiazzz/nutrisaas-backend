package mx.nutrisaas.consulta.service.impl;

import java.time.Clock;
import java.time.Instant;
import mx.nutrisaas.agenda.service.AgendaService;
import mx.nutrisaas.consulta.domain.Consulta;
import mx.nutrisaas.consulta.domain.Medicion;
import mx.nutrisaas.consulta.dto.ConsultaRequest;
import mx.nutrisaas.consulta.dto.ConsultaResponse;
import mx.nutrisaas.consulta.dto.MedicionParaCalculo;
import mx.nutrisaas.consulta.mapper.ConsultaMapper;
import mx.nutrisaas.consulta.repository.ConsultaRepository;
import mx.nutrisaas.consulta.service.ConsultaService;
import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.paciente.service.PacienteService;
import mx.nutrisaas.shared.bitacora.AccionBitacora;
import mx.nutrisaas.shared.bitacora.BitacoraService;
import mx.nutrisaas.shared.bitacora.ResultadoBitacora;
import mx.nutrisaas.shared.dto.PaginaResponse;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.exception.ReglaDeNegocioException;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConsultaServiceImpl implements ConsultaService {

    private final PacienteService pacientes;
    private final AgendaService agenda;
    private final ConsultaRepository consultas;
    private final BitacoraService bitacora;
    private final ConsultaMapper mapper;
    private final Clock reloj;

    public ConsultaServiceImpl(
            PacienteService pacientes,
            AgendaService agenda,
            ConsultaRepository consultas,
            BitacoraService bitacora,
            ConsultaMapper mapper,
            Clock reloj) {
        this.pacientes = pacientes;
        this.agenda = agenda;
        this.consultas = consultas;
        this.bitacora = bitacora;
        this.mapper = mapper;
        this.reloj = reloj;
    }

    @Override
    @Transactional(readOnly = true)
    public PaginaResponse<ConsultaResponse> listar(Long pacienteId, int pagina, int tamano) {
        pacientes.obtenerDelConsultorio(pacienteId);
        var resultado = consultas.findByPacienteIdAndConsultorioIdOrderByFechaDesc(
                pacienteId, TenantContext.consultorioIdActual(), PageRequest.of(pagina, tamano));
        return PaginaResponse.de(resultado, mapper::aResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public MedicionParaCalculo medicionParaCalculo(Long pacienteId, Long consultaId) {
        pacientes.obtenerDelConsultorio(pacienteId);
        Long consultorioId = TenantContext.consultorioIdActual();
        Consulta consulta = consultaId == null
                ? consultas
                        .findFirstByPacienteIdAndConsultorioIdOrderByFechaDesc(pacienteId, consultorioId)
                        .orElseThrow(() -> new ReglaDeNegocioException("El paciente no tiene mediciones registradas."))
                : consultas
                        .findByIdAndPacienteIdAndConsultorioId(consultaId, pacienteId, consultorioId)
                        .orElseThrow(() -> new RecursoNoEncontradoException("Consulta no encontrada."));
        Medicion medicion = consulta.getMedicion();
        return new MedicionParaCalculo(consulta.getId(), consulta.getFecha(), medicion.getPesoKg(), medicion.getTallaCm());
    }

    @Override
    @Transactional(readOnly = true)
    public long contar(Instant desde, Instant hasta) {
        return consultas.countByConsultorioIdAndFechaGreaterThanEqualAndFechaLessThan(
                TenantContext.consultorioIdActual(), desde, hasta);
    }

    @Override
    @Transactional
    public ConsultaResponse registrar(Long pacienteId, ConsultaRequest solicitud) {
        Paciente paciente = pacientes.obtenerDelConsultorio(pacienteId);
        if (!paciente.estaActivo()) {
            throw new ReglaDeNegocioException("El paciente está dado de baja; no se pueden registrar consultas.");
        }
        // Primero la cita: si no se puede atender (cancelada, de otro paciente) no se crea nada.
        if (solicitud.citaId() != null) {
            agenda.marcarAtendida(solicitud.citaId(), pacienteId);
        }
        Consulta consulta = new Consulta(
                paciente.getConsultorioId(),
                paciente.getId(),
                TenantContext.usuarioIdActual(),
                solicitud.citaId(),
                reloj.instant(),
                limpiar(solicitud.motivo()),
                limpiar(solicitud.notas()));
        consulta.asignarMedicion(new Medicion(
                consulta,
                solicitud.pesoKg(),
                solicitud.tallaCm(),
                solicitud.cinturaCm(),
                solicitud.caderaCm(),
                solicitud.porcentajeGrasa()));
        consultas.save(consulta);
        bitacora.registrarAlConfirmar(
                AccionBitacora.REGISTRAR_CONSULTA,
                ResultadoBitacora.EXITO,
                TenantContext.usuarioIdActual(),
                paciente.getConsultorioId(),
                "CONSULTA",
                consulta.getId());
        return mapper.aResponse(consulta);
    }

    private static String limpiar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<Consulta> ultimaDelPaciente(Long consultorioId, Long pacienteId) {
        return consultas.findFirstByPacienteIdAndConsultorioIdOrderByFechaDesc(pacienteId, consultorioId);
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.List<Consulta> historialDelPaciente(Long consultorioId, Long pacienteId) {
        return consultas.findByPacienteIdAndConsultorioIdOrderByFechaAsc(pacienteId, consultorioId);
    }
}
