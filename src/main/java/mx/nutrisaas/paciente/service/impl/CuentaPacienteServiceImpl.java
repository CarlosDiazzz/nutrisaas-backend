package mx.nutrisaas.paciente.service.impl;

import java.util.Optional;
import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.paciente.repository.PacienteRepository;
import mx.nutrisaas.paciente.service.CuentaPacienteService;
import mx.nutrisaas.shared.exception.AccesoDenegadoException;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CuentaPacienteServiceImpl implements CuentaPacienteService {

    private final PacienteRepository pacientes;

    public CuentaPacienteServiceImpl(PacienteRepository pacientes) {
        this.pacientes = pacientes;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Paciente> buscarPorCuenta(Long usuarioId) {
        return pacientes.findByUsuarioId(usuarioId);
    }

    @Override
    @Transactional(readOnly = true)
    public Paciente obtener(Long consultorioId, Long pacienteId) {
        return pacientes.findByIdAndConsultorioId(pacienteId, consultorioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Paciente no encontrado."));
    }

    @Override
    @Transactional(readOnly = true)
    public Paciente obtenerActivo(Long consultorioId, Long pacienteId) {
        Paciente paciente = obtener(consultorioId, pacienteId);
        if (!paciente.estaActivo()) {
            throw new AccesoDenegadoException("El paciente está dado de baja.");
        }
        return paciente;
    }

    @Override
    @Transactional
    public void vincular(Long consultorioId, Long pacienteId, Long usuarioId) {
        obtener(consultorioId, pacienteId).vincularCuenta(usuarioId);
    }
}
