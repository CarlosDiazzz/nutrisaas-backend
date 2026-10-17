package mx.nutrisaas.planes.repository;

import java.util.Collection;
import java.util.List;
import mx.nutrisaas.planes.domain.MenuAlimento;
import mx.nutrisaas.planes.domain.MenuAlimentoId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MenuRepository extends JpaRepository<MenuAlimento, MenuAlimentoId> {

    @Query("select m from MenuAlimento m where m.id.planId = :planId")
    List<MenuAlimento> buscarDelPlan(@Param("planId") Long planId);

    /** Borra el menú completo del plan; el PUT lo reemplaza con borrado y reinserción. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from MenuAlimento m where m.id.planId = :planId")
    void borrarDelPlan(@Param("planId") Long planId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from MenuAlimento m where m.id.planId = :planId and m.id.diaSemana in :dias")
    void borrarDias(@Param("planId") Long planId, @Param("dias") Collection<Short> dias);
}
