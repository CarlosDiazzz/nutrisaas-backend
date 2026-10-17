package mx.nutrisaas.catalogo.repository;

import java.util.List;
import mx.nutrisaas.catalogo.domain.TiempoComida;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TiempoComidaRepository extends JpaRepository<TiempoComida, String> {

    List<TiempoComida> findAllByOrderByOrdenAsc();
}
