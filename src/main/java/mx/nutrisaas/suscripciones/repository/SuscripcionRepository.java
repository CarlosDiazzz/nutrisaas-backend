package mx.nutrisaas.suscripciones.repository;

import java.util.Collection;
import java.util.List;
import mx.nutrisaas.suscripciones.domain.Suscripcion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SuscripcionRepository extends JpaRepository<Suscripcion, Long> {

    /** Periodos no cancelados del consultorio, del más antiguo al más reciente. */
    List<Suscripcion> findByConsultorioIdAndCanceladaEnIsNullOrderByFechaInicioAsc(Long consultorioId);

    boolean existsByConsultorioId(Long consultorioId);

    /** Todos los periodos del consultorio, también los cancelados, del más reciente al más antiguo. */
    List<Suscripcion> findByConsultorioIdOrderByFechaInicioDesc(Long consultorioId);

    /** Periodos no cancelados de varios consultorios (listados y métricas del administrador). */
    List<Suscripcion> findByConsultorioIdInAndCanceladaEnIsNull(Collection<Long> consultorioIds);
}
