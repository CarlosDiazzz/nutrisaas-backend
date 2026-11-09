package mx.nutrisaas.consulta.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import mx.nutrisaas.consulta.domain.Consulta;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConsultaRepository extends JpaRepository<Consulta, Long> {

    long countByConsultorioIdAndFechaGreaterThanEqualAndFechaLessThan(Long consultorioId, Instant desde, Instant hasta);

    /** Historial del paciente, de la más reciente a la más antigua (usa ix_consultas_historial). */
    @EntityGraph(attributePaths = "medicion")
    Page<Consulta> findByPacienteIdAndConsultorioIdOrderByFechaDesc(
            Long pacienteId, Long consultorioId, Pageable pagina);

    /** La consulta más reciente del paciente, con su medición. */
    @EntityGraph(attributePaths = "medicion")
    Optional<Consulta> findFirstByPacienteIdAndConsultorioIdOrderByFechaDesc(Long pacienteId, Long consultorioId);

    @EntityGraph(attributePaths = "medicion")
    Optional<Consulta> findByIdAndPacienteIdAndConsultorioId(Long id, Long pacienteId, Long consultorioId);

    @EntityGraph(attributePaths = "medicion")
    List<Consulta> findByPacienteIdAndConsultorioIdOrderByFechaAsc(Long pacienteId, Long consultorioId);
}
