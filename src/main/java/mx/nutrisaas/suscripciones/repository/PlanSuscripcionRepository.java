package mx.nutrisaas.suscripciones.repository;

import java.util.List;
import java.util.Optional;
import mx.nutrisaas.suscripciones.domain.PlanSuscripcion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanSuscripcionRepository extends JpaRepository<PlanSuscripcion, Short> {

    Optional<PlanSuscripcion> findByNombre(String nombre);

    List<PlanSuscripcion> findByActivoTrueOrderByPrecioMensualAsc();

    List<PlanSuscripcion> findAllByOrderByPrecioMensualAscNombreAsc();

    long countByActivoTrue();
}
