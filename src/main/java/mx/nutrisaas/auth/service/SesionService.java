package mx.nutrisaas.auth.service;

import java.time.Duration;
import java.util.UUID;
import java.util.function.Predicate;
import mx.nutrisaas.usuario.domain.Usuario;

/**
 * Ciclo de vida de los tokens de renovación (rotación, familia y detección de reutilización).
 * Lo comparten la sesión web (cookie) y la móvil (cuerpo de la respuesta); solo cambia la vigencia.
 */
public interface SesionService {

    /** Token rotado: el usuario dueño, su familia y el token nuevo en claro. */
    record Rotacion(Usuario usuario, UUID familia, String tokenNuevo) {}

    /** Guarda un token nuevo de la familia indicada y lo devuelve en claro. */
    String emitir(Long usuarioId, UUID familia, Duration vigencia);

    /**
     * Consume el token y emite su reemplazo. Reutilizar un token ya usado revoca toda su familia.
     * Un token desconocido, vencido, revocado o de un usuario que {@code aceptado} rechaza da 401.
     */
    Rotacion rotar(String tokenRenovacion, Predicate<Usuario> aceptado, Duration vigencia);

    /** Revoca la familia del token. Un token desconocido o ausente no es un error. */
    void cerrar(String tokenRenovacion);

    /** Revoca todas las sesiones del usuario (por ejemplo, al restablecer su contraseña). */
    void revocarTodas(Long usuarioId);
}
