package mx.nutrisaas.progreso.repository;

import java.util.Optional;
import mx.nutrisaas.progreso.domain.RegistroProgreso;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RegistroProgresoRepository extends JpaRepository<RegistroProgreso, Long> {

    /** El registro más reciente del paciente (usa el índice de {@code UNIQUE (paciente_id, fecha)}). */
    Optional<RegistroProgreso> findFirstByPacienteIdAndConsultorioIdOrderByFechaDesc(Long pacienteId, Long consultorioId);
}
