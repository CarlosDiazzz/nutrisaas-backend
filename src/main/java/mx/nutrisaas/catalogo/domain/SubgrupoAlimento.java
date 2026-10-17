package mx.nutrisaas.catalogo.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import org.hibernate.annotations.Immutable;

/**
 * Subgrupo con el aporte promedio por equivalente (SMAE, 4.ª ed.). La energía se guarda porque el SMAE la
 * redondea y no coincide exactamente con 4·P + 9·L + 4·HC. Catálogo global de solo lectura.
 */
@Entity
@Immutable
@Table(name = "subgrupos_alimento")
public class SubgrupoAlimento {

    @Id
    private Short id;

    @Column(name = "grupo_id", nullable = false)
    private Short grupoId;

    @Column(nullable = false, length = 80)
    private String nombre;

    @Column(name = "energia_kcal", nullable = false, precision = 5, scale = 1)
    private BigDecimal energiaKcal;

    @Column(name = "proteina_g", nullable = false, precision = 4, scale = 1)
    private BigDecimal proteinaG;

    @Column(name = "lipidos_g", nullable = false, precision = 4, scale = 1)
    private BigDecimal lipidosG;

    @Column(name = "hidratos_g", nullable = false, precision = 4, scale = 1)
    private BigDecimal hidratosG;

    protected SubgrupoAlimento() {}

    public Short getId() {
        return id;
    }

    public Short getGrupoId() {
        return grupoId;
    }

    public String getNombre() {
        return nombre;
    }

    public BigDecimal getEnergiaKcal() {
        return energiaKcal;
    }

    public BigDecimal getProteinaG() {
        return proteinaG;
    }

    public BigDecimal getLipidosG() {
        return lipidosG;
    }

    public BigDecimal getHidratosG() {
        return hidratosG;
    }
}
