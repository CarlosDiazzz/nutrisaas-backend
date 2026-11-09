package mx.nutrisaas.invitaciones.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import mx.nutrisaas.invitaciones.domain.Invitacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvitacionRepository extends JpaRepository<Invitacion, Long> {

    /** {@code SELECT … FOR UPDATE}: dos activaciones simultáneas con el mismo código se serializan. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invitacion i where i.tokenHash = :hash")
    Optional<Invitacion> buscarParaActualizar(@Param("hash") String hash);

    /** Lo mismo que {@link #buscarSinResolverParaActualizar}, sin bloquear: para consultas de solo lectura. */
    @Query("select i from Invitacion i where i.pacienteId = :pacienteId and i.aceptadaEn is null and i.revocadaEn is null")
    Optional<Invitacion> buscarSinResolver(@Param("pacienteId") Long pacienteId);

    /** La invitación sin aceptar ni revocar del paciente (a lo más una; vencida o no). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invitacion i where i.pacienteId = :pacienteId and i.aceptadaEn is null and i.revocadaEn is null")
    Optional<Invitacion> buscarSinResolverParaActualizar(@Param("pacienteId") Long pacienteId);
}
