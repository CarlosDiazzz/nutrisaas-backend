package mx.nutrisaas.notificaciones.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Aviso de la bandeja de un usuario. Se guarda siempre; el push es un envío aparte que puede fallar. */
@Entity
@Table(name = "notificaciones")
public class Notificacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false, updatable = false)
    private Long usuarioId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    private TipoNotificacion tipo;

    @Column(nullable = false, updatable = false, length = 120)
    private String titulo;

    @Column(nullable = false, updatable = false, length = 500)
    private String mensaje;

    @Column(name = "referencia_id", updatable = false)
    private Long referenciaId;

    @Column(name = "leida_en")
    private Instant leidaEn;

    // Se fija desde el reloj de la aplicación (y no desde DEFAULT now()) para que las reglas con tiempo sean probables.
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant creadaEn;

    protected Notificacion() {}

    public Notificacion(
            Long usuarioId, TipoNotificacion tipo, String titulo, String mensaje, Long referenciaId, Instant creadaEn) {
        this.usuarioId = usuarioId;
        this.tipo = tipo;
        this.titulo = titulo;
        this.mensaje = mensaje;
        this.referenciaId = referenciaId;
        this.creadaEn = creadaEn;
    }

    public void marcarLeida(Instant ahora) {
        if (leidaEn == null) {
            leidaEn = ahora;
        }
    }

    public boolean estaLeida() {
        return leidaEn != null;
    }

    public Long getId() {
        return id;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public TipoNotificacion getTipo() {
        return tipo;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getMensaje() {
        return mensaje;
    }

    public Long getReferenciaId() {
        return referenciaId;
    }

    public Instant getCreadaEn() {
        return creadaEn;
    }
}
