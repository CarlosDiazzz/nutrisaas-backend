package mx.nutrisaas.paciente.repository;

import java.util.List;
import mx.nutrisaas.paciente.domain.NivelActividad;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NivelActividadRepository extends JpaRepository<NivelActividad, String> {

    List<NivelActividad> findAllByOrderByOrdenAsc();
}
