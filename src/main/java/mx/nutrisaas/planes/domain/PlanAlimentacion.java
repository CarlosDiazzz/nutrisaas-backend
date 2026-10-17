package mx.nutrisaas.planes.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Plan de alimentación de un paciente o plantilla (sin paciente). Guarda el requerimiento que decidió el
 * nutriólogo; el estado, los hidratos y los totales se calculan.
 *
 * <p>La distribución y el menú no son colecciones de esta entidad: se reemplazan completos con borrado y
 * reinserción (ver {@code PlanRepository}), y con colecciones {@code orphanRemoval} Hibernate insertaría
 * antes de borrar y chocaría con las llaves primarias.
 */
@Entity
@Table(name = "planes_alimentacion")
public class PlanAlimentacion {

    private static final int ESCALA_DECIMAL = 1;
    private static final int ESCALA_FACTOR = 2;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consultorio_id", nullable = false, updatable = false)
    private Long consultorioId;

    @Column(name = "paciente_id", updatable = false)
    private Long pacienteId;

    @Column(name = "nutriologo_id", nullable = false, updatable = false)
    private Long nutriologoId;

    @Column(name = "consulta_id")
    private Long consultaId;

    @Column(nullable = false, length = 120)
    private String nombre;

    @Column(name = "formula_geb", nullable = false, length = 25)
    private String formulaGeb;

    @Column(name = "factor_actividad", nullable = false, precision = 3, scale = 2)
    private BigDecimal factorActividad;

    @Column(name = "kcal_objetivo", nullable = false, precision = 6, scale = 1)
    private BigDecimal kcalObjetivo;

    @Column(name = "proteina_pct", nullable = false, precision = 4, scale = 1)
    private BigDecimal proteinaPct;

    @Column(name = "lipidos_pct", nullable = false, precision = 4, scale = 1)
    private BigDecimal lipidosPct;

    @Column(name = "vigente_desde")
    private LocalDate vigenteDesde;

    @Column(name = "vigente_hasta")
    private LocalDate vigenteHasta;

    // Lo mantiene el trigger de la base; solo se lee (para «Actualizada» en el listado).
    @Column(name = "updated_at", insertable = false, updatable = false)
    private java.time.Instant actualizadoEn;

    protected PlanAlimentacion() {}

    /** Plan nuevo sin vigencia: borrador (con paciente) o plantilla (sin paciente). */
    public PlanAlimentacion(Long consultorioId, Long pacienteId, Long nutriologoId, Long consultaId) {
        this.consultorioId = consultorioId;
        this.pacienteId = pacienteId;
        this.nutriologoId = nutriologoId;
        this.consultaId = consultaId;
    }

    /** Estado calculado con la fecha de hoy en la zona horaria del consultorio. */
    public EstadoPlan estado(LocalDate hoy) {
        if (pacienteId == null) {
            return EstadoPlan.PLANTILLA;
        }
        if (vigenteDesde == null) {
            return EstadoPlan.BORRADOR;
        }
        if (vigenteDesde.isAfter(hoy)) {
            return EstadoPlan.PROGRAMADO;
        }
        if (vigenteHasta != null && vigenteHasta.isBefore(hoy)) {
            return EstadoPlan.FINALIZADO;
        }
        return EstadoPlan.VIGENTE;
    }

    /** Solo las plantillas y los borradores se editan; uno activado se duplica. */
    public boolean esEditable() {
        return vigenteDesde == null;
    }

    /**
     * Los planes de un paciente los edita cualquier nutriólogo del consultorio; una plantilla es de todos para
     * usarla, pero solo su autor la edita o la elimina.
     */
    public boolean puedeModificarla(Long usuarioId) {
        return pacienteId != null || nutriologoId.equals(usuarioId);
    }

    public boolean esPlantilla() {
        return pacienteId == null;
    }

    public void actualizarRequerimiento(
            String nombre,
            Long consultaId,
            String formulaGeb,
            BigDecimal factorActividad,
            BigDecimal kcalObjetivo,
            BigDecimal proteinaPct,
            BigDecimal lipidosPct) {
        this.nombre = nombre;
        this.consultaId = consultaId;
        this.formulaGeb = formulaGeb;
        this.factorActividad = factorActividad.setScale(ESCALA_FACTOR, RoundingMode.HALF_UP);
        this.kcalObjetivo = kcalObjetivo.setScale(ESCALA_DECIMAL, RoundingMode.HALF_UP);
        this.proteinaPct = proteinaPct.setScale(ESCALA_DECIMAL, RoundingMode.HALF_UP);
        this.lipidosPct = lipidosPct.setScale(ESCALA_DECIMAL, RoundingMode.HALF_UP);
    }

    /** El plan empieza a regir desde la fecha indicada y sin fecha de fin. */
    public void activar(LocalDate desde) {
        this.vigenteDesde = desde;
        this.vigenteHasta = null;
    }

    /** Cierra la vigencia (inclusive). Debe ser igual o posterior a {@code vigenteDesde}. */
    public void cerrar(LocalDate hasta) {
        this.vigenteHasta = hasta;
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

    public Long getNutriologoId() {
        return nutriologoId;
    }

    public Long getConsultaId() {
        return consultaId;
    }

    public String getNombre() {
        return nombre;
    }

    public String getFormulaGeb() {
        return formulaGeb;
    }

    public BigDecimal getFactorActividad() {
        return factorActividad;
    }

    public BigDecimal getKcalObjetivo() {
        return kcalObjetivo;
    }

    public BigDecimal getProteinaPct() {
        return proteinaPct;
    }

    public BigDecimal getLipidosPct() {
        return lipidosPct;
    }

    public LocalDate getVigenteDesde() {
        return vigenteDesde;
    }

    public LocalDate getVigenteHasta() {
        return vigenteHasta;
    }

    public java.time.Instant getActualizadoEn() {
        return actualizadoEn;
    }
}
