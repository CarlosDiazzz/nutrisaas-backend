package mx.nutrisaas.notificaciones.dto;

import mx.nutrisaas.notificaciones.domain.TipoNotificacion;

/** Evento que se publica al guardar una notificación; el push se envía después de que la transacción se confirme. */
public record NotificacionCreada(
        Long notificacionId, Long usuarioId, TipoNotificacion tipo, Long referenciaId, String titulo, String mensaje) {}
