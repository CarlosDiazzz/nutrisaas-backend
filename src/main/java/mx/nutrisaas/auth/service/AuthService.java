package mx.nutrisaas.auth.service;

import mx.nutrisaas.auth.dto.LoginRequest;
import mx.nutrisaas.auth.dto.RegistroRequest;
import mx.nutrisaas.auth.dto.ResultadoSesion;
import mx.nutrisaas.auth.dto.UsuarioResponse;

public interface AuthService {

    /** Crea consultorio, usuario y nutriólogo responsable en una sola transacción e inicia sesión. */
    ResultadoSesion registrar(RegistroRequest solicitud);

    ResultadoSesion iniciarSesion(LoginRequest solicitud);

    /** Rota el token de renovación. Reutilizar un token ya usado revoca toda su familia. */
    ResultadoSesion renovar(String tokenRenovacion);

    /** Revoca la familia del token. Un token desconocido o ausente no es un error. */
    void cerrarSesion(String tokenRenovacion);

    UsuarioResponse obtenerUsuarioActual();
}
