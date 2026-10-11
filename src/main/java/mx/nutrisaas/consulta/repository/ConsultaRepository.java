package mx.nutrisaas.consulta.repository;

import mx.nutrisaas.consulta.domain.Consulta;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConsultaRepository extends JpaRepository<Consulta, Long> {

    /** Historial del paciente, de la más reciente a la más antigua (usa ix_consultas_historial). */
    @EntityGraph(attributePaths = "medicion")
    Page<Consulta> findByPacienteIdAndConsultorioIdOrderByFechaDesc(
            Long pacienteId, Long consultorioId, Pageable pagina);
}
