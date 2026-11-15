package mx.nutrisaas.auth.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Predicate;
import mx.nutrisaas.auth.service.CredencialesService;
import mx.nutrisaas.usuario.domain.Usuario;
import mx.nutrisaas.usuario.service.UsuarioService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CredencialesServiceImpl implements CredencialesService {

    private final UsuarioService usuarios;
    private final PasswordEncoder codificador;
    private final Clock reloj;
    private final int maximoIntentosFallidos;
    private final Duration duracionBloqueo;
    private final String hashFicticio;

    public CredencialesServiceImpl(
            UsuarioService usuarios,
            PasswordEncoder codificador,
            Clock reloj,
            @Value("${nutrisaas.auth.max-intentos-fallidos}") int maximoIntentosFallidos,
            @Value("${nutrisaas.auth.minutos-de-bloqueo}") long minutosDeBloqueo) {
        this.usuarios = usuarios;
        this.codificador = codificador;
        this.reloj = reloj;
        this.maximoIntentosFallidos = maximoIntentosFallidos;
        this.duracionBloqueo = Duration.ofMinutes(minutosDeBloqueo);
        // Se compara contra este hash cuando el correo no existe, para que tarde lo mismo que un correo real.
        this.hashFicticio = codificador.encode(UUID.randomUUID().toString());
    }

    // El conteo de intentos fallidos debe conservarse aunque quien llama lance la excepción de credenciales.
    @Override
    @Transactional
    public Resultado verificar(String email, String contrasena, Predicate<Usuario> aplicable) {
        Instant ahora = reloj.instant();
        Usuario usuario = usuarios.buscarPorEmailParaActualizar(email).orElse(null);
        if (usuario == null) {
            codificador.matches(contrasena, hashFicticio);
            return new Resultado(null, false);
        }
        if (usuario.estaBloqueado(ahora) || !usuario.isActivo() || !aplicable.test(usuario)) {
            return new Resultado(usuario, false);
        }
        if (!codificador.matches(contrasena, usuario.getPasswordHash())) {
            usuario.registrarIntentoFallido(ahora, maximoIntentosFallidos, duracionBloqueo);
            return new Resultado(usuario, false);
        }
        return new Resultado(usuario, true);
    }

    @Override
    public void registrarAcceso(Usuario usuario) {
        usuario.registrarAcceso(reloj.instant());
    }
}
