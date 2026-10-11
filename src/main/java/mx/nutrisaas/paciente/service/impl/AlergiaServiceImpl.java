package mx.nutrisaas.paciente.service.impl;

import java.util.List;
import mx.nutrisaas.paciente.domain.AlergiaPaciente;
import mx.nutrisaas.paciente.dto.AlergiaRequest;
import mx.nutrisaas.paciente.dto.AlergiaResponse;
import mx.nutrisaas.paciente.mapper.PacienteMapper;
import mx.nutrisaas.paciente.repository.AlergiaPacienteRepository;
import mx.nutrisaas.paciente.service.AlergiaService;
import mx.nutrisaas.paciente.service.PacienteService;
import mx.nutrisaas.shared.exception.ConflictoException;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlergiaServiceImpl implements AlergiaService {

    private final PacienteService pacientes;
    private final AlergiaPacienteRepository alergias;
    private final PacienteMapper mapper;

    public AlergiaServiceImpl(PacienteService pacientes, AlergiaPacienteRepository alergias, PacienteMapper mapper) {
        this.pacientes = pacientes;
        this.alergias = alergias;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AlergiaResponse> listar(Long pacienteId) {
        pacientes.obtenerDelConsultorio(pacienteId);
        return alergias
                .findByPacienteIdAndConsultorioIdOrderBySustanciaAsc(pacienteId, TenantContext.consultorioIdActual())
                .stream()
                .map(mapper::aResponse)
                .toList();
    }

    @Override
    @Transactional
    public AlergiaResponse agregar(Long pacienteId, AlergiaRequest solicitud) {
        pacientes.obtenerDelConsultorio(pacienteId);
        Long consultorioId = TenantContext.consultorioIdActual();
        String sustancia = solicitud.sustancia().trim();
        if (alergias.existsByPacienteIdAndConsultorioIdAndSustanciaIgnoreCase(pacienteId, consultorioId, sustancia)) {
            throw new ConflictoException("Esa sustancia ya está registrada para el paciente.");
        }
        String observaciones = solicitud.observaciones() == null || solicitud.observaciones().isBlank()
                ? null
                : solicitud.observaciones().trim();
        return mapper.aResponse(alergias.save(
                new AlergiaPaciente(consultorioId, pacienteId, sustancia, solicitud.tipo(), observaciones)));
    }

    @Override
    @Transactional
    public void quitar(Long pacienteId, Long alergiaId) {
        pacientes.obtenerDelConsultorio(pacienteId);
        AlergiaPaciente alergia = alergias
                .findByIdAndPacienteIdAndConsultorioId(alergiaId, pacienteId, TenantContext.consultorioIdActual())
                .orElseThrow(() -> new RecursoNoEncontradoException("Alergia no encontrada."));
        alergias.delete(alergia);
    }
}
