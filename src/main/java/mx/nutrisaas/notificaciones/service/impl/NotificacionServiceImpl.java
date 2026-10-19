package mx.nutrisaas.notificaciones.service.impl;

import java.time.Clock;
import mx.nutrisaas.notificaciones.domain.Notificacion;
import mx.nutrisaas.notificaciones.domain.TipoNotificacion;
import mx.nutrisaas.notificaciones.dto.NotificacionCreada;
import mx.nutrisaas.notificaciones.dto.NotificacionResponse;
import mx.nutrisaas.notificaciones.repository.NotificacionRepository;
import mx.nutrisaas.notificaciones.service.NotificacionService;
import mx.nutrisaas.shared.dto.PaginaResponse;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificacionServiceImpl implements NotificacionService {

    private final NotificacionRepository notificaciones;
    private final ApplicationEventPublisher eventos;
    private final Clock reloj;

    public NotificacionServiceImpl(NotificacionRepository notificaciones, ApplicationEventPublisher eventos, Clock reloj) {
        this.notificaciones = notificaciones;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    @Override
    @Transactional
    public void notificar(Long usuarioId, TipoNotificacion tipo, String titulo, String mensaje, Long referenciaId) {
        Notificacion nueva = notificaciones.save(new Notificacion(usuarioId, tipo, titulo, mensaje, referenciaId, reloj.instant()));
        eventos.publishEvent(new NotificacionCreada(nueva.getId(), usuarioId, tipo, referenciaId, titulo, mensaje));
    }

    @Override
    @Transactional(readOnly = true)
    public PaginaResponse<NotificacionResponse> listar(int pagina, int tamano) {
        var resultado = notificaciones.findByUsuarioIdOrderByCreadaEnDescIdDesc(
                TenantContext.usuarioIdActual(), PageRequest.of(pagina, tamano));
        return PaginaResponse.de(resultado, NotificacionServiceImpl::aResponse);
    }

    @Override
    @Transactional
    public NotificacionResponse marcarLeida(Long id) {
        Notificacion notificacion = notificaciones.findByIdAndUsuarioId(id, TenantContext.usuarioIdActual())
                .orElseThrow(() -> new RecursoNoEncontradoException("Aviso no encontrado."));
        notificacion.marcarLeida(reloj.instant());
        return aResponse(notificacion);
    }

    @Override
    @Transactional
    public void marcarTodasLeidas() {
        notificaciones.marcarTodasLeidas(TenantContext.usuarioIdActual(), reloj.instant());
    }

    @Override
    @Transactional(readOnly = true)
    public long contarSinLeer(Long usuarioId) {
        return notificaciones.countByUsuarioIdAndLeidaEnIsNull(usuarioId);
    }

    private static NotificacionResponse aResponse(Notificacion n) {
        return new NotificacionResponse(
                n.getId(), n.getTipo(), n.getTitulo(), n.getMensaje(), n.getReferenciaId(), n.estaLeida(), n.getCreadaEn());
    }
}
