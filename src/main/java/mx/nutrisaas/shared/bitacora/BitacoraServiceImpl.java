package mx.nutrisaas.shared.bitacora;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class BitacoraServiceImpl implements BitacoraService {

    private static final Logger log = LoggerFactory.getLogger(BitacoraServiceImpl.class);

    private static final String INSERTAR = """
            INSERT INTO bitacora_accesos (usuario_id, consultorio_id, accion, recurso, recurso_id, resultado)
            VALUES (:usuarioId, :consultorioId, :accion, :recurso, :recursoId, :resultado)
            """;

    private static final String INSERTAR_CON_DETALLE = """
            INSERT INTO bitacora_accesos (usuario_id, consultorio_id, accion, recurso, recurso_id, resultado, detalle)
            VALUES (:usuarioId, :consultorioId, :accion, :recurso, :recursoId, :resultado, :detalle)
            """;
    private static final int LONGITUD_MAXIMA_DETALLE = 255;
    private static final String INSERTAR_UNA_VEZ = """
            INSERT INTO bitacora_accesos (usuario_id, consultorio_id, accion, recurso, recurso_id, resultado)
            SELECT :usuarioId, :consultorioId, :accion, :recurso, :recursoId, 'EXITO'
            WHERE NOT EXISTS (
              SELECT 1 FROM bitacora_accesos
              WHERE usuario_id = :usuarioId AND accion = :accion AND ocurrido_en >= :desde)
            """;

    private final JdbcClient jdbc;
    // Referencia al proxy: la transacción REQUIRES_NEW solo se aplica a llamadas que pasan por él.
    private final BitacoraService proxy;

    public BitacoraServiceImpl(JdbcClient jdbc, @Lazy BitacoraService proxy) {
        this.jdbc = jdbc;
        this.proxy = proxy;
    }

    @Override
    public void registrarAlConfirmar(
            AccionBitacora accion,
            ResultadoBitacora resultado,
            Long usuarioId,
            Long consultorioId,
            String recurso,
            Long recursoId) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            proxy.registrar(accion, resultado, usuarioId, consultorioId, recurso, recursoId);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                proxy.registrar(accion, resultado, usuarioId, consultorioId, recurso, recursoId);
            }
        });
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrar(
            AccionBitacora accion,
            ResultadoBitacora resultado,
            Long usuarioId,
            Long consultorioId,
            String recurso,
            Long recursoId) {
        try {
            jdbc.sql(INSERTAR)
                    .param("usuarioId", usuarioId)
                    .param("consultorioId", consultorioId)
                    .param("accion", accion.name())
                    .param("recurso", recurso)
                    .param("recursoId", recursoId)
                    .param("resultado", resultado.name())
                    .update();
        } catch (DataAccessException ex) {
            // La bitácora no debe tumbar la operación del usuario; el fallo queda en el log del servidor.
            log.error("No se pudo registrar la bitácora ({} {})", accion, resultado, ex);
        }
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrarConDetalle(
            AccionBitacora accion,
            ResultadoBitacora resultado,
            Long usuarioId,
            Long consultorioId,
            String recurso,
            Long recursoId,
            String detalle) {
        try {
            jdbc.sql(INSERTAR_CON_DETALLE)
                    .param("usuarioId", usuarioId)
                    .param("consultorioId", consultorioId)
                    .param("accion", accion.name())
                    .param("recurso", recurso)
                    .param("recursoId", recursoId)
                    .param("resultado", resultado.name())
                    .param("detalle", recortar(detalle))
                    .update();
        } catch (DataAccessException ex) {
            log.error("No se pudo registrar la bitácora ({} {})", accion, resultado, ex);
        }
    }

    private static String recortar(String detalle) {
        if (detalle == null || detalle.length() <= LONGITUD_MAXIMA_DETALLE) {
            return detalle;
        }
        return detalle.substring(0, LONGITUD_MAXIMA_DETALLE - 1) + "…";
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrarUnaVezDesde(
            AccionBitacora accion, Long usuarioId, Long consultorioId, String recurso, Long recursoId, Instant desde) {
        try {
            jdbc.sql(INSERTAR_UNA_VEZ)
                    .param("usuarioId", usuarioId)
                    .param("consultorioId", consultorioId)
                    .param("accion", accion.name())
                    .param("recurso", recurso)
                    .param("recursoId", recursoId)
                    .param("desde", java.sql.Timestamp.from(desde))
                    .update();
        } catch (DataAccessException ex) {
            log.error("No se pudo registrar la bitácora ({})", accion, ex);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existe(AccionBitacora accion, Long usuarioId, String recurso) {
        return jdbc.sql("""
                        SELECT EXISTS (
                          SELECT 1 FROM bitacora_accesos
                          WHERE usuario_id = :usuarioId AND accion = :accion AND recurso = :recurso AND resultado = 'EXITO')
                        """)
                .param("usuarioId", usuarioId)
                .param("accion", accion.name())
                .param("recurso", recurso)
                .query(Boolean.class)
                .single();
    }
}
