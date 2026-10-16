package mx.nutrisaas.catalogo.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import org.hibernate.annotations.Immutable;

/**
 * Alimento del catálogo: la {@code cantidad} de su {@code unidad} equivale a UN equivalente de su subgrupo.
 * Catálogo global (sin consultorio) y de solo lectura para los nutriólogos.
 */
@Entity
@Immutable
@Table(name = "alimentos")
public class Alimento {

    @Id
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

    protected Alimento() {}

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
}
