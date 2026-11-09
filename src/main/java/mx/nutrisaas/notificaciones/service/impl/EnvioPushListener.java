package mx.nutrisaas.notificaciones.service.impl;

import java.util.List;
import java.util.Map;
import mx.nutrisaas.config.PushConfig;
import mx.nutrisaas.notificaciones.domain.DispositivoPush;
import mx.nutrisaas.notificaciones.dto.NotificacionCreada;
import mx.nutrisaas.notificaciones.push.MensajePush;
import mx.nutrisaas.notificaciones.push.NotificadorPush;
import mx.nutrisaas.notificaciones.push.ResultadoPush;
import mx.nutrisaas.notificaciones.push.ResultadoPush.Estado;
import mx.nutrisaas.notificaciones.repository.DispositivoPushRepository;
import mx.nutrisaas.notificaciones.service.DispositivoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Envía el push después de que se confirma la transacción que creó la notificación y en un hilo aparte: si el
 * push falla, la cita o el plan ya quedaron guardados y el aviso sigue en la bandeja.
 */
@Component
public class EnvioPushListener {

    private static final Logger log = LoggerFactory.getLogger(EnvioPushListener.class);

    private final DispositivoPushRepository dispositivos;
    private final DispositivoService servicioDeDispositivos;
    private final NotificadorPush notificador;

    public EnvioPushListener(
            DispositivoPushRepository dispositivos, DispositivoService servicioDeDispositivos, NotificadorPush notificador) {
        this.dispositivos = dispositivos;
        this.servicioDeDispositivos = servicioDeDispositivos;
        this.notificador = notificador;
    }

    // fallbackExecution: también se envía si quien notifica lo hace fuera de una transacción.
    @Async(PushConfig.EJECUTOR_PUSH)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void alCrearseUnaNotificacion(NotificacionCreada evento) {
        List<DispositivoPush> destinos = dispositivos.findByUsuarioId(evento.usuarioId());
        if (destinos.isEmpty()) {
            return;
        }
        try {
            procesar(evento, destinos);
        } catch (RuntimeException ex) {
            // Un fallo inesperado no debe perderse en silencio: se registra con el id de la notificación.
            log.error("No se pudo enviar el push de la notificación {}", evento.notificacionId(), ex);
        }
    }

    private void procesar(NotificacionCreada evento, List<DispositivoPush> destinos) {
        Map<String, Object> datos = Map.of("tipo", evento.tipo().name(), "id", evento.referenciaId() == null ? "" : evento.referenciaId());
        List<MensajePush> mensajes = destinos.stream()
                .map(d -> new MensajePush(d.getExpoPushToken(), evento.titulo(), evento.mensaje(), datos))
                .toList();
        for (ResultadoPush resultado : notificador.enviar(mensajes)) {
            if (resultado.estado() == Estado.DISPOSITIVO_NO_REGISTRADO) {
                servicioDeDispositivos.quitarPorToken(resultado.token());
            } else if (resultado.estado() == Estado.ERROR) {
                log.warn("El push de la notificación {} no se entregó a Expo ({})", evento.notificacionId(), resultado.detalle());
            }
        }
    }
}
