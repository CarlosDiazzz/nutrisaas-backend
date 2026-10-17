package mx.nutrisaas.planes.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Llave natural: el número de equivalentes depende del plan, el tiempo de comida y el subgrupo. */
@Embeddable
public record DistribucionEquivalenteId(
        @Column(name = "plan_id") Long planId,
        @Column(name = "tiempo_comida") String tiempoComida,
        @Column(name = "subgrupo_id") Short subgrupoId) {}
