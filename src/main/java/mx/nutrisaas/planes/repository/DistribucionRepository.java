package mx.nutrisaas.planes.repository;

import java.util.List;
import mx.nutrisaas.planes.domain.DistribucionEquivalente;
import mx.nutrisaas.planes.domain.DistribucionEquivalenteId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DistribucionRepository extends JpaRepository<DistribucionEquivalente, DistribucionEquivalenteId> {

    @Query("select d from DistribucionEquivalente d where d.id.planId = :planId")
    List<DistribucionEquivalente> buscarDelPlan(@Param("planId") Long planId);

    @Query("select count(d) > 0 from DistribucionEquivalente d where d.id.planId = :planId")
    boolean existeEnElPlan(@Param("planId") Long planId);

    /** Borra la cuadrícula completa del plan; el PUT la reemplaza con borrado y reinserción. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from DistribucionEquivalente d where d.id.planId = :planId")
    void borrarDelPlan(@Param("planId") Long planId);
}
