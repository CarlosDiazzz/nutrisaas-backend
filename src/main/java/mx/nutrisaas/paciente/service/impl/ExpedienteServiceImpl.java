package mx.nutrisaas.paciente.service.impl;

import java.util.Optional;
import mx.nutrisaas.paciente.domain.Expediente;
import mx.nutrisaas.paciente.domain.NivelActividad;
import mx.nutrisaas.paciente.dto.ExpedienteRequest;
import mx.nutrisaas.paciente.dto.ExpedienteResponse;
import mx.nutrisaas.paciente.dto.NivelActividadResponse;
import mx.nutrisaas.paciente.mapper.PacienteMapper;
import mx.nutrisaas.paciente.repository.ExpedienteRepository;
import mx.nutrisaas.paciente.repository.NivelActividadRepository;
import mx.nutrisaas.paciente.service.ExpedienteService;
import mx.nutrisaas.paciente.service.PacienteService;
import mx.nutrisaas.shared.bitacora.AccionBitacora;
import mx.nutrisaas.shared.bitacora.BitacoraService;
import mx.nutrisaas.shared.bitacora.ResultadoBitacora;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.exception.ReglaDeNegocioException;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExpedienteServiceImpl implements ExpedienteService {

    private final PacienteService pacientes;
    private final ExpedienteRepository expedientes;
    private final NivelActividadRepository niveles;
    private final BitacoraService bitacora;
    private final PacienteMapper mapper;

    public ExpedienteServiceImpl(
            PacienteService pacientes,
            ExpedienteRepository expedientes,
            NivelActividadRepository niveles,
            BitacoraService bitacora,
            PacienteMapper mapper) {
        this.pacientes = pacientes;
        this.expedientes = expedientes;
        this.niveles = niveles;
        this.bitacora = bitacora;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public ExpedienteResponse obtener(Long pacienteId) {
        Expediente expediente = buscar(pacienteId);
        bitacora.registrarAlConfirmar(
                AccionBitacora.CONSULTAR_EXPEDIENTE,
                ResultadoBitacora.EXITO,
                TenantContext.usuarioIdActual(),
                TenantContext.consultorioIdActual(),
                "EXPEDIENTE",
                pacienteId);
        return aResponse(expediente);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<NivelActividadResponse> nivelActividad(Long pacienteId) {
        String codigo = buscar(pacienteId).getNivelActividad();
        return codigo == null ? Optional.empty() : niveles.findById(codigo).map(mapper::aResponse);
    }

    @Override
    @Transactional
    public ExpedienteResponse actualizar(Long pacienteId, ExpedienteRequest solicitud) {
        Expediente expediente = buscar(pacienteId);
        String nivel = limpiar(solicitud.nivelActividad());
        if (nivel != null && !niveles.existsById(nivel)) {
            throw new ReglaDeNegocioException("El nivel de actividad no existe.");
        }
        expediente.actualizar(
                limpiar(solicitud.antecedentesHeredofamiliares()),
                limpiar(solicitud.antecedentesPatologicos()),
                limpiar(solicitud.medicamentos()),
                limpiar(solicitud.habitosAlimentarios()),
                nivel,
                limpiar(solicitud.objetivo()));
        return aResponse(expediente);
    }

    // Verifica primero que el paciente sea del consultorio (404 y bitácora si no lo es).
    private Expediente buscar(Long pacienteId) {
        pacientes.obtenerDelConsultorio(pacienteId);
        return expedientes
                .findByPacienteIdAndConsultorioId(pacienteId, TenantContext.consultorioIdActual())
                .orElseThrow(() -> new RecursoNoEncontradoException("Expediente no encontrado."));
    }

    private ExpedienteResponse aResponse(Expediente expediente) {
        NivelActividad nivel =
                expediente.getNivelActividad() == null ? null : niveles.findById(expediente.getNivelActividad()).orElse(null);
        return mapper.aResponse(expediente, nivel);
    }

    private static String limpiar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
