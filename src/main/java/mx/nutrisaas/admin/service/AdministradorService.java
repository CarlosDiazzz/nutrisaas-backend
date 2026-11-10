package mx.nutrisaas.admin.service;

import mx.nutrisaas.admin.domain.Administrador;

/** Cuentas de los administradores de la plataforma. No hay registro público: el primero se crea al arrancar. */
public interface AdministradorService {

    /** Contraseña mínima de un administrador: 14 caracteres. */
    int LONGITUD_MINIMA_CONTRASENA = 14;

    /**
     * Crea la cuenta (con la contraseña cifrada) y su perfil.
     *
     * @throws mx.nutrisaas.shared.exception.SolicitudInvalidaException si la contraseña tiene menos de 14 caracteres
     * @throws mx.nutrisaas.shared.exception.ConflictoException si el correo ya tiene una cuenta
     */
    Administrador crear(String email, String contrasena, String nombre, String primerApellido, String segundoApellido);

    Administrador obtenerPorUsuarioId(Long usuarioId);

    boolean existeAlguno();
}
