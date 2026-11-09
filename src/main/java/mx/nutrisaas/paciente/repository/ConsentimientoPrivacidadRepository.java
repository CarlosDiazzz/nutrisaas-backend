package mx.nutrisaas.paciente.repository;

import java.util.List;
import mx.nutrisaas.paciente.domain.ConsentimientoPrivacidad;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConsentimientoPrivacidadRepository extends JpaRepository<ConsentimientoPrivacidad, Long> {

    /** Los consentimientos del paciente que no se han revocado, del más reciente al más antiguo. */
    @Query("""
            select c from ConsentimientoPrivacidad c
            where c.pacienteId = :pacienteId and c.consultorioId = :consultorioId and c.revocadoEn is null
            order by c.otorgadoEn desc, c.id desc""")
    List<ConsentimientoPrivacidad> vigentesDelPaciente(
            @Param("pacienteId") Long pacienteId, @Param("consultorioId") Long consultorioId);
}
