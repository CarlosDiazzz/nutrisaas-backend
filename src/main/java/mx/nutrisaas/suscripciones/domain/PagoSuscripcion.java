package mx.nutrisaas.suscripciones.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Pago manual que registra el administrador. Cada pago origina exactamente un periodo de suscripción
 * ({@code suscripcionId}). El monto es lo que realmente se cobró (puede llevar descuento): no se deriva del precio.
 */
@Entity
@Table(name = "pagos_suscripcion")
public class PagoSuscripcion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consultorio_id", nullable = false, updatable = false)
    private Long consultorioId;

    @Column(name = "suscripcion_id", nullable = false, updatable = false)
    private Long suscripcionId;

    @Column(nullable = false, updatable = false)
    private BigDecimal monto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private MetodoPago metodo;

    @Column(length = 80, updatable = false)
    private String referencia;

    @Column(name = "pagado_el", nullable = false, updatable = false)
    private LocalDate pagadoEl;

    @Column(name = "registrado_por", nullable = false, updatable = false)
    private Long registradoPor;

    @Column(length = 255, updatable = false)
    private String notas;

    protected PagoSuscripcion() {}

    public PagoSuscripcion(
            Long consultorioId,
            Long suscripcionId,
            BigDecimal monto,
            MetodoPago metodo,
            String referencia,
            LocalDate pagadoEl,
            Long registradoPor,
            String notas) {
        this.consultorioId = consultorioId;
        this.suscripcionId = suscripcionId;
        this.monto = monto;
        this.metodo = metodo;
        this.referencia = referencia;
        this.pagadoEl = pagadoEl;
        this.registradoPor = registradoPor;
        this.notas = notas;
    }

    public Long getId() {
        return id;
    }

    public Long getSuscripcionId() {
        return suscripcionId;
    }

    public BigDecimal getMonto() {
        return monto;
    }

    public MetodoPago getMetodo() {
        return metodo;
    }

    public String getReferencia() {
        return referencia;
    }

    public LocalDate getPagadoEl() {
        return pagadoEl;
    }

    public String getNotas() {
        return notas;
    }
}
