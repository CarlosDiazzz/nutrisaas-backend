package mx.nutrisaas.notificaciones.repository;

import java.util.List;
import mx.nutrisaas.notificaciones.domain.DispositivoPush;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DispositivoPushRepository extends JpaRepository<DispositivoPush, Long> {

    List<DispositivoPush> findByUsuarioId(Long usuarioId);

    /**
     * Registra el token o, si ya existía (de la misma cuenta o de otra), lo reasigna a esta cuenta: un teléfono
     * pertenece a quien inició sesión en él. La restricción {@code UNIQUE (expo_push_token)} resuelve las carreras.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            value = """
                    INSERT INTO dispositivos_push (usuario_id, expo_push_token, plataforma, ultimo_uso_en)
                    VALUES (:usuarioId, :token, :plataforma, now())
                    ON CONFLICT (expo_push_token)
                    DO UPDATE SET usuario_id = EXCLUDED.usuario_id, plataforma = EXCLUDED.plataforma, ultimo_uso_en = now()""",
            nativeQuery = true)
    int registrar(@Param("usuarioId") Long usuarioId, @Param("token") String token, @Param("plataforma") String plataforma);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from DispositivoPush d where d.usuarioId = :usuarioId and d.expoPushToken = :token")
    int quitar(@Param("usuarioId") Long usuarioId, @Param("token") String token);

    /** Lo usa el envío cuando Expo dice que el dispositivo ya no existe, sin importar de quién sea. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from DispositivoPush d where d.expoPushToken = :token")
    int quitarPorToken(@Param("token") String token);
}
