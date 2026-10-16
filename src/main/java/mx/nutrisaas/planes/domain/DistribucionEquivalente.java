package mx.nutrisaas.planes.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/** Equivalentes de un subgrupo en un tiempo de comida de un plan. Las celdas en 0 no existen. */
@Entity
@Table(name = "distribucion_equivalentes")
public class DistribucionEquivalente {

    @EmbeddedId
    private DistribucionEquivalenteId id;

    @Column(name = "consultorio_id", nullable = false)
    private Long consultorioId;

    @Column(nullable = false, precision = 4, scale = 1)
    private BigDecimal equivalentes;

    protected DistribucionEquivalente() {}

    public DistribucionEquivalente(
            Long consultorioId, Long planId, String tiempoComida, Short subgrupoId, BigDecimal equivalentes) {
        this.id = new DistribucionEquivalenteId(planId, tiempoComida, subgrupoId);
        this.consultorioId = consultorioId;
        this.equivalentes = equivalentes;
    }

    public DistribucionEquivalenteId getId() {
        return id;
    }

    public BigDecimal getEquivalentes() {
        return equivalentes;
    }
}
