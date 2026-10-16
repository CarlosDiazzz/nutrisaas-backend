package mx.nutrisaas.catalogo.repository;

import java.util.List;
import mx.nutrisaas.catalogo.domain.GrupoAlimento;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GrupoAlimentoRepository extends JpaRepository<GrupoAlimento, Short> {

    List<GrupoAlimento> findAll();
}
