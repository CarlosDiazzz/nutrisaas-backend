package mx.nutrisaas.auth.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import javax.crypto.SecretKey;
import mx.nutrisaas.shared.tenant.UsuarioAutenticado;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Emite y valida el JWT de acceso (HS256, 15 minutos).
 * Claims: {@code sub} (id de usuario), {@code rol}, {@code consultorioId}, {@code nombre} y, en las
 * cuentas de paciente, {@code pacienteId}.
 */
@Service
public class JwtService {

    private static final String CLAIM_ROL = "rol";
    private static final String CLAIM_CONSULTORIO = "consultorioId";
    private static final String CLAIM_NOMBRE = "nombre";
    private static final String CLAIM_PACIENTE = "pacienteId";

    private final SecretKey clave;
    private final Duration duracion;
    private final Clock reloj;

    public JwtService(
            @Value("${nutrisaas.jwt.secreto}") String secreto,
            @Value("${nutrisaas.jwt.expiracion-minutos}") long expiracionMinutos,
            Clock reloj) {
        // hmacShaKeyFor exige al menos 256 bits: un secreto corto impide arrancar la aplicación.
        this.clave = Keys.hmacShaKeyFor(secreto.getBytes(StandardCharsets.UTF_8));
        this.duracion = Duration.ofMinutes(expiracionMinutos);
        this.reloj = reloj;
    }

    public String generar(UsuarioAutenticado usuario) {
        Instant ahora = reloj.instant();
        return Jwts.builder()
                .subject(String.valueOf(usuario.id()))
                .claim(CLAIM_ROL, usuario.rol())
                .claim(CLAIM_CONSULTORIO, usuario.consultorioId())
                .claim(CLAIM_NOMBRE, usuario.nombre())
                .claim(CLAIM_PACIENTE, usuario.pacienteId())
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(ahora.plus(duracion)))
                .signWith(clave)
                .compact();
    }

    /** Devuelve el usuario del token, o vacío si la firma no coincide, expiró o está mal formado. */
    public Optional<UsuarioAutenticado> validar(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(clave)
                    .clock(() -> Date.from(reloj.instant()))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            Number consultorio = claims.get(CLAIM_CONSULTORIO, Number.class);
            Number paciente = claims.get(CLAIM_PACIENTE, Number.class);
            return Optional.of(new UsuarioAutenticado(
                    Long.valueOf(claims.getSubject()),
                    claims.get(CLAIM_ROL, String.class),
                    consultorio == null ? null : consultorio.longValue(),
                    claims.get(CLAIM_NOMBRE, String.class),
                    paciente == null ? null : paciente.longValue()));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public long segundosDeVigencia() {
        return duracion.toSeconds();
    }
}
