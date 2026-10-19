package mx.nutrisaas.notificaciones.push;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuración del envío de push ({@code nutrisaas.push.*}).
 *
 * @param url endpoint de envío de Expo
 * @param accessToken token de acceso de EAS; opcional (solo hace falta con la seguridad reforzada activada)
 * @param tiempoMaximoMs tiempo máximo de conexión y de espera de la respuesta
 * @param tamanoDelLote mensajes por petición (Expo admite hasta 100)
 * @param canal canal de Android por el que se muestran las notificaciones
 */
@ConfigurationProperties(prefix = "nutrisaas.push")
public record PushProperties(String url, String accessToken, int tiempoMaximoMs, int tamanoDelLote, String canal) {}
