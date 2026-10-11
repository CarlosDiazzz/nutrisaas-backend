package mx.nutrisaas.paciente.service.impl;

import java.util.List;
import mx.nutrisaas.paciente.dto.NivelActividadResponse;
import mx.nutrisaas.paciente.mapper.PacienteMapper;
import mx.nutrisaas.paciente.repository.NivelActividadRepository;
import mx.nutrisaas.paciente.service.NivelActividadService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NivelActividadServiceImpl implements NivelActividadService {

    private final NivelActividadRepository repositorio;
    private final PacienteMapper mapper;

    public NivelActividadServiceImpl(NivelActividadRepository repositorio, PacienteMapper mapper) {
        this.repositorio = repositorio;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<NivelActividadResponse> listar() {
        return repositorio.findAllByOrderByOrdenAsc().stream().map(mapper::aResponse).toList();
    }
}
