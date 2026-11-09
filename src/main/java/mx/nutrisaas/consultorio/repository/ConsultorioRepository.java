package mx.nutrisaas.consultorio.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import mx.nutrisaas.consultorio.domain.Consultorio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConsultorioRepository extends JpaRepository<Consultorio, Long> {

    /** {@code SELECT … FOR UPDATE}: serializa las altas que comparten un límite del plan. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Consultorio c WHERE c.id = :id")
    Optional<Consultorio> bloquearPorId(@Param("id") Long id);
}
