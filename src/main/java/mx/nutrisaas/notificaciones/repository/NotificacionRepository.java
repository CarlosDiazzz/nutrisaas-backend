package mx.nutrisaas.notificaciones.repository;

import java.time.Instant;
import java.util.Optional;
import mx.nutrisaas.notificaciones.domain.Notificacion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {

    /** La bandeja, de la más reciente a la más antigua (usa ix_notificaciones_bandeja). */
    Page<Notificacion> findByUsuarioIdOrderByCreadaEnDescIdDesc(Long usuarioId, Pageable pagina);

    Optional<Notificacion> findByIdAndUsuarioId(Long id, Long usuarioId);

    long countByUsuarioIdAndLeidaEnIsNull(Long usuarioId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Notificacion n set n.leidaEn = :ahora where n.usuarioId = :usuarioId and n.leidaEn is null")
    int marcarTodasLeidas(@Param("usuarioId") Long usuarioId, @Param("ahora") Instant ahora);
}
