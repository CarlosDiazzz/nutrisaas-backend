package mx.nutrisaas.progreso.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import mx.nutrisaas.progreso.domain.RegistroProgreso;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RegistroProgresoRepository extends JpaRepository<RegistroProgreso, Long> {

    /** El registro más reciente del paciente (usa el índice de {@code UNIQUE (paciente_id, fecha)}). */
    Optional<RegistroProgreso> findFirstByPacienteIdAndConsultorioIdOrderByFechaDesc(Long pacienteId, Long consultorioId);

    Optional<RegistroProgreso> findByPacienteIdAndConsultorioIdAndFecha(Long pacienteId, Long consultorioId, LocalDate fecha);

    List<RegistroProgreso> findByPacienteIdAndConsultorioIdOrderByFechaAsc(Long pacienteId, Long consultorioId);

    /**
     * Crea o actualiza el registro del día en una sola sentencia: si dos peticiones del mismo día llegan a la vez,
     * la restricción {@code UNIQUE (paciente_id, fecha)} decide cuál inserta y la otra actualiza, sin errores.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            value = """
                    INSERT INTO registros_progreso (consultorio_id, paciente_id, fecha, peso_kg, cintura_cm, notas)
                    VALUES (:consultorioId, :pacienteId, :fecha, :pesoKg, :cinturaCm, :notas)
                    ON CONFLICT (paciente_id, fecha)
                    DO UPDATE SET peso_kg = EXCLUDED.peso_kg, cintura_cm = EXCLUDED.cintura_cm, notas = EXCLUDED.notas""",
            nativeQuery = true)
    int guardar(
            @Param("consultorioId") Long consultorioId,
            @Param("pacienteId") Long pacienteId,
            @Param("fecha") LocalDate fecha,
            @Param("pesoKg") BigDecimal pesoKg,
            @Param("cinturaCm") BigDecimal cinturaCm,
            @Param("notas") String notas);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from RegistroProgreso r where r.pacienteId = :pacienteId and r.consultorioId = :consultorioId and r.fecha = :fecha")
    int borrar(@Param("pacienteId") Long pacienteId, @Param("consultorioId") Long consultorioId, @Param("fecha") LocalDate fecha);
}
