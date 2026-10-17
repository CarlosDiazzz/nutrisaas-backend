package mx.nutrisaas.planes.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/** Alimento concreto de un día y tiempo de comida del menú de un plan. */
@Entity
@Table(name = "menu_alimentos")
public class MenuAlimento {

    @EmbeddedId
    private MenuAlimentoId id;

    @Column(name = "consultorio_id", nullable = false)
    private Long consultorioId;

    @Column(nullable = false, precision = 4, scale = 1)
    private BigDecimal equivalentes;

    protected MenuAlimento() {}

    public MenuAlimento(
            Long consultorioId, Long planId, short diaSemana, String tiempoComida, Long alimentoId, BigDecimal equivalentes) {
        this.id = new MenuAlimentoId(planId, diaSemana, tiempoComida, alimentoId);
        this.consultorioId = consultorioId;
        this.equivalentes = equivalentes;
    }

    public MenuAlimentoId getId() {
        return id;
    }

    public BigDecimal getEquivalentes() {
        return equivalentes;
    }
}
