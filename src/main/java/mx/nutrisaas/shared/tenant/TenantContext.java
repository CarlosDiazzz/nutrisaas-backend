package mx.nutrisaas.shared.tenant;

import mx.nutrisaas.shared.exception.AccesoDenegadoException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Identifica el consultorio (tenant) de la petición actual.
 *
 * <p>El {@code consultorioId} sale <b>solo</b> del JWT ya validado; nunca del body,
 * de un {@code @PathVariable} ni de un {@code @RequestParam}. Toda consulta de datos
 * de un consultorio debe filtrar por este valor.
 */
public final class TenantContext {

    private TenantContext() {}

    public static UsuarioAutenticado usuarioActual() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion != null && autenticacion.getPrincipal() instanceof UsuarioAutenticado usuario) {
            return usuario;
        }
        throw new AccesoDenegadoException("No hay un usuario autenticado en la petición.");
    }

    public static Long consultorioIdActual() {
        Long consultorioId = usuarioActual().consultorioId();
        if (consultorioId == null) {
            throw new AccesoDenegadoException("El usuario no pertenece a ningún consultorio.");
        }
        return consultorioId;
    }

    /** El paciente sale solo del JWT: las rutas del paciente nunca reciben su identificador. */
    public static Long pacienteIdActual() {
        Long pacienteId = usuarioActual().pacienteId();
        if (pacienteId == null) {
            throw new AccesoDenegadoException("La cuenta no corresponde a un paciente.");
        }
        return pacienteId;
    }

    public static Long usuarioIdActual() {
        return usuarioActual().id();
    }
}
