package mx.nutrisaas.auth.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Predicate;
import mx.nutrisaas.auth.domain.RefreshToken;
import mx.nutrisaas.auth.repository.RefreshTokenRepository;
import mx.nutrisaas.auth.security.TokenRenovacion;
import mx.nutrisaas.auth.service.SesionService;
import mx.nutrisaas.shared.exception.NoAutenticadoException;
import mx.nutrisaas.usuario.domain.Usuario;
import mx.nutrisaas.usuario.service.UsuarioService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SesionServiceImpl implements SesionService {

    static final String MENSAJE_SESION_EXPIRADA = "Tu sesión expiró. Inicia sesión de nuevo.";

    private final RefreshTokenRepository tokens;
    private final UsuarioService usuarios;
    private final Clock reloj;

    public SesionServiceImpl(RefreshTokenRepository tokens, UsuarioService usuarios, Clock reloj) {
        this.tokens = tokens;
        this.usuarios = usuarios;
        this.reloj = reloj;
    }

    @Override
    @Transactional
    public String emitir(Long usuarioId, UUID familia, Duration vigencia) {
        String tokenEnClaro = TokenRenovacion.generar();
        tokens.save(new RefreshToken(
                usuarioId, familia, TokenRenovacion.hash(tokenEnClaro), reloj.instant().plus(vigencia)));
        return tokenEnClaro;
    }

    // Si se detecta la reutilización de un token, la revocación de la familia debe confirmarse.
    @Override
    @Transactional(noRollbackFor = NoAutenticadoException.class)
    public Rotacion rotar(String tokenRenovacion, Predicate<Usuario> aceptado, Duration vigencia) {
        Instant ahora = reloj.instant();
        RefreshToken token = tokens.buscarParaActualizar(TokenRenovacion.hash(tokenRenovacion))
                .orElseThrow(() -> new NoAutenticadoException(MENSAJE_SESION_EXPIRADA));

        if (token.fueUsado()) {
            tokens.revocarFamilia(token.getFamilia(), ahora);
            throw new NoAutenticadoException(MENSAJE_SESION_EXPIRADA);
        }
        if (token.estaRevocadoOExpirado(ahora)) {
            throw new NoAutenticadoException(MENSAJE_SESION_EXPIRADA);
        }
        Usuario usuario = usuarios.obtener(token.getUsuarioId());
        if (!usuario.isActivo() || !aceptado.test(usuario)) {
            throw new NoAutenticadoException(MENSAJE_SESION_EXPIRADA);
        }
        token.marcarUsado(ahora);
        return new Rotacion(usuario, token.getFamilia(), emitir(usuario.getId(), token.getFamilia(), vigencia));
    }

    @Override
    @Transactional
    public void cerrar(String tokenRenovacion) {
        if (tokenRenovacion == null || tokenRenovacion.isBlank()) {
            return;
        }
        tokens.buscarParaActualizar(TokenRenovacion.hash(tokenRenovacion))
                .ifPresent(token -> tokens.revocarFamilia(token.getFamilia(), reloj.instant()));
    }

    @Override
    @Transactional
    public void revocarTodas(Long usuarioId) {
        tokens.revocarTodosDelUsuario(usuarioId, reloj.instant());
    }
}
