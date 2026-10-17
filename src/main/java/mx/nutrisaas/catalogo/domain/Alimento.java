package mx.nutrisaas.catalogo.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Alimento del catálogo: la {@code cantidad} de su {@code unidad} equivale a UN equivalente de su subgrupo.
 *
 * <p>Con {@code consultorioId} nulo es del catálogo global del SMAE (solo lectura para los nutriólogos); con valor,
 * es un alimento importado o propio de ese consultorio. Los nutrientes por 100 g son los publicados por la fuente.
 */
@Entity
@Table(name = "alimentos")
public class Alimento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "subgrupo_id", nullable = false)
    private Short subgrupoId;

    @Column(nullable = false, length = 120)
    private String nombre;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal cantidad;

    @Column(name = "unidad_id", nullable = false)
    private Short unidadId;

    @Column(name = "peso_bruto_g", precision = 6, scale = 1)
    private BigDecimal pesoBrutoG;

    @Column(name = "peso_neto_g", precision = 6, scale = 1)
    private BigDecimal pesoNetoG;

    @Column(nullable = false)
    private boolean activo;

    @Column(name = "consultorio_id", updatable = false)
    private Long consultorioId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private FuenteAlimento fuente = FuenteAlimento.SMAE;

    @Column(name = "fuente_id", length = 40, updatable = false)
    private String fuenteId;

    @Column(name = "energia_kcal_100g", precision = 6, scale = 2)
    private BigDecimal energiaKcal100g;

    @Column(name = "proteina_g_100g", precision = 6, scale = 2)
    private BigDecimal proteinaG100g;

    @Column(name = "lipidos_g_100g", precision = 6, scale = 2)
    private BigDecimal lipidosG100g;

    @Column(name = "hidratos_g_100g", precision = 6, scale = 2)
    private BigDecimal hidratosG100g;

    @Column(name = "importado_en", updatable = false)
    private Instant importadoEn;

    protected Alimento() {}

    /** Alimento nuevo de un consultorio (importado o propio). El catálogo global del SMAE no se crea desde la API. */
    public static Alimento delConsultorio(Long consultorioId, FuenteAlimento fuente, String fuenteId, Instant importadoEn) {
        Alimento alimento = new Alimento();
        alimento.consultorioId = consultorioId;
        alimento.fuente = fuente;
        alimento.fuenteId = fuenteId;
        alimento.importadoEn = importadoEn;
        alimento.activo = true;
        return alimento;
    }

    /** Datos que el nutriólogo puede editar de un alimento de su consultorio. */
    public void actualizar(
            String nombre,
            Short subgrupoId,
            BigDecimal cantidad,
            Short unidadId,
            BigDecimal pesoNetoG,
            BigDecimal energiaKcal100g,
            BigDecimal proteinaG100g,
            BigDecimal lipidosG100g,
            BigDecimal hidratosG100g) {
        this.nombre = nombre;
        this.subgrupoId = subgrupoId;
        this.cantidad = cantidad;
        this.unidadId = unidadId;
        this.pesoNetoG = pesoNetoG;
        this.energiaKcal100g = energiaKcal100g;
        this.proteinaG100g = proteinaG100g;
        this.lipidosG100g = lipidosG100g;
        this.hidratosG100g = hidratosG100g;
    }

    public void desactivar() {
        this.activo = false;
    }

    public void reactivar() {
        this.activo = true;
    }

    public Long getId() {
        return id;
    }

    public Short getSubgrupoId() {
        return subgrupoId;
    }

    public String getNombre() {
        return nombre;
    }

    public BigDecimal getCantidad() {
        return cantidad;
    }

    public Short getUnidadId() {
        return unidadId;
    }

    public BigDecimal getPesoBrutoG() {
        return pesoBrutoG;
    }

    public BigDecimal getPesoNetoG() {
        return pesoNetoG;
    }

    public boolean isActivo() {
        return activo;
    }

    public Long getConsultorioId() {
        return consultorioId;
    }

    public FuenteAlimento getFuente() {
        return fuente;
    }

    public String getFuenteId() {
        return fuenteId;
    }

    public BigDecimal getEnergiaKcal100g() {
        return energiaKcal100g;
    }

    public BigDecimal getProteinaG100g() {
        return proteinaG100g;
    }

    public BigDecimal getLipidosG100g() {
        return lipidosG100g;
    }

    public BigDecimal getHidratosG100g() {
        return hidratosG100g;
    }

    public Instant getImportadoEn() {
        return importadoEn;
    }

    /** {@code true} si es del catálogo global del SMAE (visible para todos los consultorios). */
    public boolean esGlobal() {
        return consultorioId == null;
    }
}
