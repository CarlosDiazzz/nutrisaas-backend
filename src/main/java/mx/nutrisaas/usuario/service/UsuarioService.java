package mx.nutrisaas.usuario.service;

import java.util.Optional;
import mx.nutrisaas.usuario.domain.RolUsuario;
import mx.nutrisaas.usuario.domain.Usuario;

public interface UsuarioService {

    /** Crea una cuenta con la contraseña cifrada. Lanza 409 si el correo ya existe. */
    Usuario crear(String email, String contrasenaPlana, RolUsuario rol);

    Optional<Usuario> buscarPorEmail(String email);

    /** Como {@link #buscarPorEmail}, pero bloquea la fila hasta el fin de la transacción (inicio de sesión). */
    Optional<Usuario> buscarPorEmailParaActualizar(String email);

    Usuario obtener(Long id);

    /** Reemplaza la contraseña y reinicia el contador de intentos y el bloqueo. */
    void cambiarContrasena(Long id, String contrasenaPlana);
}
