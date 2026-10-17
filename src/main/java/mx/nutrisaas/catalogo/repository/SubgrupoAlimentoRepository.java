package mx.nutrisaas.catalogo.repository;

import java.util.List;
import mx.nutrisaas.catalogo.domain.SubgrupoAlimento;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubgrupoAlimentoRepository extends JpaRepository<SubgrupoAlimento, Short> {

    List<SubgrupoAlimento> findAll();
}
