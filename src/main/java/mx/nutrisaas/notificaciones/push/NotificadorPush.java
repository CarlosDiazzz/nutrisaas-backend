package mx.nutrisaas.notificaciones.push;

import java.util.List;

/** Envía push a los teléfonos. Los servicios dependen de este puerto, no de Expo. */
public interface NotificadorPush {

    /**
     * Envía los mensajes y devuelve un resultado por mensaje, en el mismo orden. No lanza excepciones por fallas
     * de red o de Expo: las devuelve como {@link ResultadoPush.Estado#ERROR}.
     */
    List<ResultadoPush> enviar(List<MensajePush> mensajes);
}
