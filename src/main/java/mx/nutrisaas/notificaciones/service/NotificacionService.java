package mx.nutrisaas.notificaciones.service;

import mx.nutrisaas.notificaciones.domain.TipoNotificacion;
import mx.nutrisaas.notificaciones.dto.NotificacionResponse;
import mx.nutrisaas.shared.dto.PaginaResponse;

/** Bandeja de avisos. La bandeja y las marcas de lectura son siempre las del usuario del JWT. */
public interface NotificacionService {

    /**
     * Guarda el aviso en la transacción del evento que lo origina y publica un evento: el push se envía después del
     * commit, así que si el evento se revierte no se manda nada y si el push falla el aviso ya está guardado.
     */
    void notificar(Long usuarioId, TipoNotificacion tipo, String titulo, String mensaje, Long referenciaId);

    PaginaResponse<NotificacionResponse> listar(int pagina, int tamano);

    /** @throws mx.nutrisaas.shared.exception.RecursoNoEncontradoException si no es del usuario */
    NotificacionResponse marcarLeida(Long id);

    void marcarTodasLeidas();

    long contarSinLeer(Long usuarioId);
}
