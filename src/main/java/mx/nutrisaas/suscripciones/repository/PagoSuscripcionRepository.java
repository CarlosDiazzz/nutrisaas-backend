package mx.nutrisaas.suscripciones.repository;

import java.util.Collection;
import java.util.List;
import mx.nutrisaas.suscripciones.domain.PagoSuscripcion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PagoSuscripcionRepository extends JpaRepository<PagoSuscripcion, Long> {

    List<PagoSuscripcion> findBySuscripcionIdIn(Collection<Long> suscripcionIds);
}
