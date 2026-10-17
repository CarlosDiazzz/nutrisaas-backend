package mx.nutrisaas.consultorio.repository;

import java.util.List;
import mx.nutrisaas.consultorio.domain.HorarioAtencion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HorarioAtencionRepository extends JpaRepository<HorarioAtencion, Long> {

    List<HorarioAtencion> findByConsultorioIdOrderByDiaSemanaAscHoraInicioAsc(Long consultorioId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from HorarioAtencion h where h.consultorioId = :consultorioId")
    void eliminarPorConsultorio(@Param("consultorioId") Long consultorioId);
}
