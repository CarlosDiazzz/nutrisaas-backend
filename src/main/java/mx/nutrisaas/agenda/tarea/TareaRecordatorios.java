package mx.nutrisaas.agenda.tarea;

import mx.nutrisaas.agenda.service.RecordatorioService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Dispara el envío de recordatorios cada hora (el cron se configura en {@code nutrisaas.recordatorios.cron}). */
@Component
@ConditionalOnProperty(name = "nutrisaas.recordatorios.activado", havingValue = "true", matchIfMissing = true)
public class TareaRecordatorios {

    private static final Logger log = LoggerFactory.getLogger(TareaRecordatorios.class);

    private final RecordatorioService servicio;

    public TareaRecordatorios(RecordatorioService servicio) {
        this.servicio = servicio;
    }

    @Scheduled(cron = "${nutrisaas.recordatorios.cron}")
    public void enviarRecordatorios() {
        int enviados = servicio.enviarPendientes();
        log.info("Recordatorios enviados: {}", enviados);
    }
}
