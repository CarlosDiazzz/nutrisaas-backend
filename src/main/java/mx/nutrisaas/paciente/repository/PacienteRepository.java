package mx.nutrisaas.paciente.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import mx.nutrisaas.paciente.domain.Paciente;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PacienteRepository extends JpaRepository<Paciente, Long> {

    /** Todo acceso a un paciente filtra por consultorio: uno de otro consultorio simplemente no existe. */
    Optional<Paciente> findByIdAndConsultorioId(Long id, Long consultorioId);

    List<Paciente> findByIdInAndConsultorioId(Collection<Long> ids, Long consultorioId);

    Optional<Paciente> findByUsuarioId(Long usuarioId);

    long countByConsultorioIdAndFechaBajaIsNull(Long consultorioId);
}
