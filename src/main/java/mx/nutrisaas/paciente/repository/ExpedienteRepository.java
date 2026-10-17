package mx.nutrisaas.paciente.repository;

import java.util.Optional;
import mx.nutrisaas.paciente.domain.Expediente;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExpedienteRepository extends JpaRepository<Expediente, Long> {

    Optional<Expediente> findByPacienteIdAndConsultorioId(Long pacienteId, Long consultorioId);
}
