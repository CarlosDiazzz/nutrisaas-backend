package mx.nutrisaas.notificaciones.service.impl;

import mx.nutrisaas.notificaciones.dto.DispositivoRequest;
import mx.nutrisaas.notificaciones.repository.DispositivoPushRepository;
import mx.nutrisaas.notificaciones.service.DispositivoService;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DispositivoServiceImpl implements DispositivoService {

    private final DispositivoPushRepository dispositivos;

    public DispositivoServiceImpl(DispositivoPushRepository dispositivos) {
        this.dispositivos = dispositivos;
    }

    @Override
    @Transactional
    public void registrar(DispositivoRequest solicitud) {
        dispositivos.registrar(TenantContext.usuarioIdActual(), solicitud.expoPushToken(), solicitud.plataforma().name());
    }

    @Override
    @Transactional
    public void quitar(String expoPushToken) {
        if (dispositivos.quitar(TenantContext.usuarioIdActual(), expoPushToken) == 0) {
            throw new RecursoNoEncontradoException("Dispositivo no encontrado.");
        }
    }

    @Override
    @Transactional
    public void quitarPorToken(String expoPushToken) {
        dispositivos.quitarPorToken(expoPushToken);
    }
}
