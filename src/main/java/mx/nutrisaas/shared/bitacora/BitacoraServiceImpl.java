package mx.nutrisaas.shared.bitacora;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BitacoraServiceImpl implements BitacoraService {

    private static final Logger log = LoggerFactory.getLogger(BitacoraServiceImpl.class);

    private static final String INSERTAR = """
            INSERT INTO bitacora_accesos (usuario_id, consultorio_id, accion, recurso, recurso_id, resultado)
            VALUES (:usuarioId, :consultorioId, :accion, :recurso, :recursoId, :resultado)
            """;

    private final JdbcClient jdbc;

    public BitacoraServiceImpl(JdbcClient jdbc) {
        this.jdbc = jdbc;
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
}
