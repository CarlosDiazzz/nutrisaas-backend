package mx.nutrisaas.notificaciones.push;

import java.util.Map;

/**
 * Un push para un dispositivo.
 *
 * @param data lo que la app usa para abrir la pantalla correcta: {@code { tipo, id }}
 */
public record MensajePush(String token, String titulo, String cuerpo, Map<String, Object> data) {}
