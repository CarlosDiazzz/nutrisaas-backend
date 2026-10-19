package mx.nutrisaas.progreso.tarea;

import mx.nutrisaas.progreso.service.RecordatorioProgresoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Corre cada hora ({@code nutrisaas.progreso-semanal.cron}); el servicio decide, por consultorio, si en su zona
 * horaria es el día y la hora del aviso (lunes a las 9:00 por defecto).
 */
@Component
@ConditionalOnProperty(name = "nutrisaas.progreso-semanal.activado", havingValue = "true", matchIfMissing = true)
public class TareaProgresoSemanal {

    private static final Logger log = LoggerFactory.getLogger(TareaProgresoSemanal.class);

    private final RecordatorioProgresoService servicio;

    public TareaProgresoSemanal(RecordatorioProgresoService servicio) {
        this.servicio = servicio;
    }

    @Scheduled(cron = "${nutrisaas.progreso-semanal.cron}")
    public void recordarRegistroDePeso() {
        int avisos = servicio.enviarPendientes();
        if (avisos > 0) {
            log.info("Recordatorios de peso creados: {}", avisos);
        }
    }
}
