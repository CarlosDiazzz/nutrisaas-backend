package mx.nutrisaas.nutriologo.repository;

import java.util.List;
import java.util.Optional;
import mx.nutrisaas.nutriologo.domain.Nutriologo;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NutriologoRepository extends JpaRepository<Nutriologo, Long> {

    List<Nutriologo> findByConsultorioIdOrderByPrimerApellidoAscNombreAsc(Long consultorioId);

    Optional<Nutriologo> findByUsuarioIdAndConsultorioId(Long usuarioId, Long consultorioId);

    Optional<Nutriologo> findFirstByConsultorioIdAndEsResponsableTrue(Long consultorioId);
}
