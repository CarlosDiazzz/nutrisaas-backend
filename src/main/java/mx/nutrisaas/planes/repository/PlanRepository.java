package mx.nutrisaas.planes.repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import mx.nutrisaas.planes.domain.PlanAlimentacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlanRepository extends JpaRepository<PlanAlimentacion, Long> {

    Optional<PlanAlimentacion> findByIdAndConsultorioId(Long id, Long consultorioId);

    /** Planes del paciente, el que empieza más tarde primero; los borradores (sin fecha) van al final. */
    @Query("""
            select p from PlanAlimentacion p
            where p.pacienteId = :pacienteId and p.consultorioId = :consultorioId
            order by p.vigenteDesde desc nulls last, p.id desc""")
    List<PlanAlimentacion> listarDelPaciente(
            @Param("pacienteId") Long pacienteId, @Param("consultorioId") Long consultorioId);

    /** El plan que rige el día {@code hoy} (a lo más uno: lo garantiza la restricción {@code planes_un_vigente}). */
    @Query("""
            select p from PlanAlimentacion p
            where p.pacienteId = :pacienteId and p.consultorioId = :consultorioId
              and p.vigenteDesde <= :hoy and (p.vigenteHasta is null or p.vigenteHasta >= :hoy)""")
    Optional<PlanAlimentacion> buscarVigente(
            @Param("pacienteId") Long pacienteId,
            @Param("consultorioId") Long consultorioId,
            @Param("hoy") LocalDate hoy);

    /**
     * Planes vigentes o programados del paciente que siguen rigiendo en {@code desde} o después, bloqueados con
     * {@code SELECT … FOR UPDATE}: dos activaciones simultáneas no pueden cerrar el mismo plan a la vez.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select p from PlanAlimentacion p
            where p.pacienteId = :pacienteId and p.consultorioId = :consultorioId and p.id <> :planId
              and p.vigenteDesde is not null
              and (p.vigenteHasta is null or p.vigenteHasta >= :desde)
            order by p.vigenteDesde""")
    List<PlanAlimentacion> bloquearQueRigenDesde(
            @Param("pacienteId") Long pacienteId,
            @Param("consultorioId") Long consultorioId,
            @Param("planId") Long planId,
            @Param("desde") LocalDate desde);

    /**
     * Planes del consultorio para el listado: plantillas (sin paciente) o planes de pacientes, con búsqueda por nombre
     * (texto en minúsculas con los comodines de LIKE ya escapados; vacío para todos). Los más recientes primero.
     */
    @Query("""
            select p from PlanAlimentacion p
            where p.consultorioId = :consultorioId
              and ((:plantilla = true and p.pacienteId is null) or (:plantilla = false and p.pacienteId is not null))
              and (:texto = '' or lower(p.nombre) like concat('%', :texto, '%') escape '\\')
            order by p.id desc""")
    org.springframework.data.domain.Page<PlanAlimentacion> listar(
            @Param("consultorioId") Long consultorioId,
            @Param("plantilla") boolean plantilla,
            @Param("texto") String texto,
            org.springframework.data.domain.Pageable pagina);
}
