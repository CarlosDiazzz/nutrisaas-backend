package mx.nutrisaas.paciente.repository;

import java.util.List;
import java.util.Optional;
import mx.nutrisaas.paciente.domain.AlergiaPaciente;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlergiaPacienteRepository extends JpaRepository<AlergiaPaciente, Long> {

    List<AlergiaPaciente> findByPacienteIdAndConsultorioIdOrderBySustanciaAsc(Long pacienteId, Long consultorioId);

    Optional<AlergiaPaciente> findByIdAndPacienteIdAndConsultorioId(Long id, Long pacienteId, Long consultorioId);

    boolean existsByPacienteIdAndConsultorioIdAndSustanciaIgnoreCase(
            Long pacienteId, Long consultorioId, String sustancia);
}
