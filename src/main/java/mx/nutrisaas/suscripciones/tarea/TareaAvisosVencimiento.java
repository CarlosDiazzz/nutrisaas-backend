package mx.nutrisaas.suscripciones.tarea;

import mx.nutrisaas.suscripciones.service.AvisoVencimientoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Corre cada hora ({@code nutrisaas.suscripcion.avisos.cron}); el servicio decide, por consultorio, si en su zona
 * horaria son las 8:00 y si toca avisar (7 días, 1 día o el día en que vence).
 */
@Component
@ConditionalOnProperty(name = "nutrisaas.suscripcion.avisos.activado", havingValue = "true", matchIfMissing = true)
public class TareaAvisosVencimiento {

    private static final Logger log = LoggerFactory.getLogger(TareaAvisosVencimiento.class);

    private final AvisoVencimientoService servicio;

    public TareaAvisosVencimiento(AvisoVencimientoService servicio) {
        this.servicio = servicio;
    }

    @Scheduled(cron = "${nutrisaas.suscripcion.avisos.cron}")
    public void avisarVencimientos() {
        int avisos = servicio.enviarPendientes();
        if (avisos > 0) {
            log.info("Avisos de vencimiento enviados: {}", avisos);
        }
    }
}
