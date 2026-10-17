package mx.nutrisaas.agenda.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import mx.nutrisaas.agenda.domain.Cita;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CitaRepository extends JpaRepository<Cita, Long> {

    Optional<Cita> findByIdAndConsultorioId(Long id, Long consultorioId);

    /**
     * Citas que tocan el rango [desde, hasta). Con {@code 0} en un filtro de id no se filtra por él
     * (los identificadores reales son mayores a 0).
     */
    @Query("""
            select c from Cita c
            where c.consultorioId = :consultorioId
              and (:nutriologoId = 0L or c.nutriologoId = :nutriologoId)
              and (:pacienteId = 0L or c.pacienteId = :pacienteId)
              and c.inicio < :hasta and c.fin > :desde
            order by c.inicio
            """)
    List<Cita> buscarEnRango(
            @Param("consultorioId") Long consultorioId,
            @Param("nutriologoId") Long nutriologoId,
            @Param("pacienteId") Long pacienteId,
            @Param("desde") Instant desde,
            @Param("hasta") Instant hasta);

    /** Citas vigentes (no canceladas) del nutriólogo que se empalman con [inicio, fin), sin contar {@code excluirId}. */
    @Query("""
            select c from Cita c
            where c.consultorioId = :consultorioId and c.nutriologoId = :nutriologoId
              and c.estado <> mx.nutrisaas.agenda.domain.EstadoCita.CANCELADA
              and c.inicio < :fin and c.fin > :inicio
              and c.id <> :excluirId
            order by c.inicio
            """)
    List<Cita> buscarEmpalmadas(
            @Param("consultorioId") Long consultorioId,
            @Param("nutriologoId") Long nutriologoId,
            @Param("inicio") Instant inicio,
            @Param("fin") Instant fin,
            @Param("excluirId") Long excluirId);

    long countByConsultorioIdAndRecordatorioEnviadoEnGreaterThanEqualAndRecordatorioEnviadoEnLessThan(
            Long consultorioId, Instant desde, Instant hasta);
}
