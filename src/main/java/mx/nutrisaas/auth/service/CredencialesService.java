package mx.nutrisaas.auth.service;

import java.util.function.Predicate;
import mx.nutrisaas.usuario.domain.Usuario;

/** Verificación de correo y contraseña con bloqueo por intentos fallidos; la usan el login web y el móvil. */
public interface CredencialesService {

    /**
     * @param usuario la cuenta si el correo existe (para la bitácora); nulo si no existe
     * @param correctas {@code true} solo si la cuenta puede entrar y la contraseña coincide
     */
    record Resultado(Usuario usuario, boolean correctas) {}

    /**
     * Una cuenta bloqueada, inactiva o que {@code aplicable} rechaza no prueba la contraseña, para que no
     * se pueda adivinar durante el bloqueo. Una contraseña incorrecta cuenta como intento fallido.
     * No lanza excepción: quien llama decide cómo responder y qué registrar en la bitácora.
     */
    Resultado verificar(String email, String contrasena, Predicate<Usuario> aplicable);

    /** Reinicia los intentos fallidos y el bloqueo, y anota el último acceso. */
    void registrarAcceso(Usuario usuario);
}
