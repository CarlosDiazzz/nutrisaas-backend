package mx.nutrisaas.invitaciones.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Invitación para que un paciente active su cuenta de la app. Solo se guarda el hash del código; el código
 * en claro viaja únicamente en el correo. Su estado (pendiente, vencida, aceptada o revocada) se calcula.
 */
@Entity
@Table(name = "invitaciones")
public class Invitacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consultorio_id", nullable = false, updatable = false)
    private Long consultorioId;

    @Column(name = "paciente_id", nullable = false, updatable = false)
    private Long pacienteId;

    @Column(nullable = false, updatable = false, length = 150)
    private String email;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "token_hash", nullable = false, updatable = false, length = 64)
    private String tokenHash;

    @Column(name = "expira_en", nullable = false, updatable = false)
    private Instant expiraEn;

    @Column(name = "aceptada_en")
    private Instant aceptadaEn;

    @Column(name = "revocada_en")
    private Instant revocadaEn;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant creadaEn;

    protected Invitacion() {}

    public Invitacion(Long consultorioId, Long pacienteId, String email, String tokenHash, Instant expiraEn) {
        this.consultorioId = consultorioId;
        this.pacienteId = pacienteId;
        this.email = email;
        this.tokenHash = tokenHash;
        this.expiraEn = expiraEn;
    }

    /** Sin aceptar ni revocar, aunque ya haya vencido. */
    public boolean estaSinResolver() {
        return aceptadaEn == null && revocadaEn == null;
    }

    public boolean estaVigente(Instant ahora) {
        return estaSinResolver() && expiraEn.isAfter(ahora);
    }

    public void revocar(Instant ahora) {
        this.revocadaEn = ahora;
    }

    public void aceptar(Instant ahora) {
        this.aceptadaEn = ahora;
    }

    public Long getId() {
        return id;
    }

    public Long getConsultorioId() {
        return consultorioId;
    }

    public Long getPacienteId() {
        return pacienteId;
    }

    public String getEmail() {
        return email;
    }

    public Instant getExpiraEn() {
        return expiraEn;
    }
}
