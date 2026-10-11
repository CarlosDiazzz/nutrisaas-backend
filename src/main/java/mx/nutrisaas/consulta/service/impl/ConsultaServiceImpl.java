package mx.nutrisaas.consulta.service.impl;

import java.time.Clock;
import mx.nutrisaas.consulta.domain.Consulta;
import mx.nutrisaas.consulta.domain.Medicion;
import mx.nutrisaas.consulta.dto.ConsultaRequest;
import mx.nutrisaas.consulta.dto.ConsultaResponse;
import mx.nutrisaas.consulta.mapper.ConsultaMapper;
import mx.nutrisaas.consulta.repository.ConsultaRepository;
import mx.nutrisaas.consulta.service.ConsultaService;
import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.paciente.service.PacienteService;
import mx.nutrisaas.shared.bitacora.AccionBitacora;
import mx.nutrisaas.shared.bitacora.BitacoraService;
import mx.nutrisaas.shared.bitacora.ResultadoBitacora;
import mx.nutrisaas.shared.dto.PaginaResponse;
import mx.nutrisaas.shared.exception.ReglaDeNegocioException;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConsultaServiceImpl implements ConsultaService {

    private final PacienteService pacientes;
    private final ConsultaRepository consultas;
    private final BitacoraService bitacora;
    private final ConsultaMapper mapper;
    private final Clock reloj;

    public ConsultaServiceImpl(
            PacienteService pacientes,
            ConsultaRepository consultas,
            BitacoraService bitacora,
            ConsultaMapper mapper,
            Clock reloj) {
        this.pacientes = pacientes;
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
    @Transactional
    public ConsultaResponse registrar(Long pacienteId, ConsultaRequest solicitud) {
        Paciente paciente = pacientes.obtenerDelConsultorio(pacienteId);
        if (!paciente.estaActivo()) {
            throw new ReglaDeNegocioException("El paciente está dado de baja; no se pueden registrar consultas.");
        }
        Consulta consulta = new Consulta(
                paciente.getConsultorioId(),
                paciente.getId(),
                TenantContext.usuarioIdActual(),
                null,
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
}
