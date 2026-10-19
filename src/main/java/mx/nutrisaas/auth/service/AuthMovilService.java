package mx.nutrisaas.auth.service;

import mx.nutrisaas.auth.dto.LoginMovilRequest;
import mx.nutrisaas.auth.dto.SesionMovilResponse;
import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.usuario.domain.Usuario;

/** Sesión de la aplicación móvil: solo cuentas PACIENTE, con el token de renovación en el cuerpo. */
public interface AuthMovilService {

    /**
     * Credenciales incorrectas: 401 con el mensaje genérico y el mismo bloqueo que la web.
     * Credenciales correctas de otro rol: 403.
     */
    SesionMovilResponse iniciarSesion(LoginMovilRequest solicitud);

    /** Rota el token de renovación. Reutilizar uno ya usado revoca toda su sesión. */
    SesionMovilResponse renovar(String tokenRenovacion);

    /** Revoca la sesión del token. Un token desconocido no es un error. */
    void cerrarSesion(String tokenRenovacion);

    /** Abre una sesión nueva para una cuenta ya verificada (la usa la activación de la invitación). */
    SesionMovilResponse abrirSesion(Usuario usuario, Paciente paciente);
}
