package mx.nutrisaas.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Token de renovación. Solo se guarda su hash SHA-256; el token en claro viaja
 * únicamente en la cookie. Todos los tokens rotados de una sesión comparten {@code familia}.
 */
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(nullable = false)
    private UUID familia;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "token_hash", nullable = false, length = 64, unique = true)
    private String tokenHash;

    @Column(name = "expira_en", nullable = false)
    private Instant expiraEn;

    @Column(name = "usado_en")
    private Instant usadoEn;

    @Column(name = "revocado_en")
    private Instant revocadoEn;

    protected RefreshToken() {}

    public RefreshToken(Long usuarioId, UUID familia, String tokenHash, Instant expiraEn) {
        this.usuarioId = usuarioId;
        this.familia = familia;
        this.tokenHash = tokenHash;
        this.expiraEn = expiraEn;
    }

    public boolean estaVigente(Instant ahora) {
        return revocadoEn == null && usadoEn == null && expiraEn.isAfter(ahora);
    }

    public boolean estaRevocadoOExpirado(Instant ahora) {
        return revocadoEn != null || !expiraEn.isAfter(ahora);
    }

    public boolean fueUsado() {
        return usadoEn != null;
    }

    public void marcarUsado(Instant ahora) {
        this.usadoEn = ahora;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public UUID getFamilia() {
        return familia;
    }
}
