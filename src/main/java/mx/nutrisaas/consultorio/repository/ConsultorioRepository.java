package mx.nutrisaas.consultorio.repository;

import mx.nutrisaas.consultorio.domain.Consultorio;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConsultorioRepository extends JpaRepository<Consultorio, Long> {}
