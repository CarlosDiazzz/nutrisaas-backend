package mx.nutrisaas.notificaciones.service;

import mx.nutrisaas.notificaciones.dto.DispositivoRequest;

/** Teléfonos del usuario autenticado que reciben push. */
public interface DispositivoService {

    /** Registra el token o lo reasigna a esta cuenta si ya existía con otra. */
    void registrar(DispositivoRequest solicitud);

    /** Quita el token propio; uno ajeno o inexistente responde 404. */
    void quitar(String expoPushToken);

    /** Borra el dispositivo cuyo token Expo ya no reconoce, sin importar de quién sea. */
    void quitarPorToken(String expoPushToken);
}
