package mx.nutrisaas.catalogo.repository;

import java.util.List;
import mx.nutrisaas.catalogo.domain.UnidadMedida;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UnidadMedidaRepository extends JpaRepository<UnidadMedida, Short> {

    List<UnidadMedida> findAll();
}
