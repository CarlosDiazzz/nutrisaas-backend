package mx.nutrisaas.suscripciones.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Un periodo de servicio de un consultorio: {@code [fechaInicio, fechaFin)}. {@code fechaFin} es el primer día
 * sin servicio, como en el {@code EXCLUDE} de la base; el último día con servicio ({@link #vence()}) es el
 * anterior. El precio es el pactado en ese periodo y no cambia aunque el plan cambie de precio.
 */
@Entity
@Table(name = "suscripciones")
public class Suscripcion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consultorio_id", nullable = false, updatable = false)
    private Long consultorioId;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "plan_id", nullable = false, updatable = false)
    private PlanSuscripcion plan;

    @Column(name = "es_prueba", nullable = false, updatable = false)
    private boolean esPrueba;

    @Column(name = "precio_mensual", nullable = false, updatable = false)
    private BigDecimal precioMensual;

    @Column(name = "fecha_inicio", nullable = false, updatable = false)
    private LocalDate fechaInicio;

    @Column(name = "fecha_fin", nullable = false, updatable = false)
    private LocalDate fechaFin;

    @Column(name = "cancelada_en")
    private Instant canceladaEn;

    protected Suscripcion() {}

    private Suscripcion(Long consultorioId, PlanSuscripcion plan, boolean esPrueba, BigDecimal precio, LocalDate inicio, LocalDate fin) {
        this.consultorioId = consultorioId;
        this.plan = plan;
        this.esPrueba = esPrueba;
        this.precioMensual = precio;
        this.fechaInicio = inicio;
        this.fechaFin = fin;
    }

    /** Prueba gratuita: sin costo, del día {@code inicio} durante {@code dias} días. */
    public static Suscripcion prueba(Long consultorioId, PlanSuscripcion plan, LocalDate inicio, int dias) {
        return new Suscripcion(consultorioId, plan, true, BigDecimal.ZERO, inicio, inicio.plusDays(dias));
    }

    /** Periodo pagado: {@code [inicio, fin)} con el precio pactado en ese momento. */
    public static Suscripcion pagada(
            Long consultorioId, PlanSuscripcion plan, BigDecimal precioPactado, LocalDate inicio, LocalDate fin) {
        return new Suscripcion(consultorioId, plan, false, precioPactado, inicio, fin);
    }

    /** Un periodo cancelado (por ejemplo, por un cambio de plan) deja de contar. */
    public void cancelar(Instant ahora) {
        this.canceladaEn = ahora;
    }

    /** Rige el día {@code hoy}: {@code fechaInicio <= hoy < fechaFin} y no está cancelado. */
    public boolean rigeEl(LocalDate hoy) {
        return canceladaEn == null && !hoy.isBefore(fechaInicio) && hoy.isBefore(fechaFin);
    }

    /** Último día con servicio. */
    public LocalDate vence() {
        return fechaFin.minusDays(1);
    }

    public Long getId() {
        return id;
    }

    public Long getConsultorioId() {
        return consultorioId;
    }

    public PlanSuscripcion getPlan() {
        return plan;
    }

    public boolean esPrueba() {
        return esPrueba;
    }

    public BigDecimal getPrecioMensual() {
        return precioMensual;
    }

    public LocalDate getFechaInicio() {
        return fechaInicio;
    }

    public LocalDate getFechaFin() {
        return fechaFin;
    }

    public Instant getCanceladaEn() {
        return canceladaEn;
    }
}
