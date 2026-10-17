package mx.nutrisaas.planes.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Llave natural del menú: plan, día (lunes = 1), tiempo de comida y alimento. */
@Embeddable
public record MenuAlimentoId(
        @Column(name = "plan_id") Long planId,
        @Column(name = "dia_semana") short diaSemana,
        @Column(name = "tiempo_comida") String tiempoComida,
        @Column(name = "alimento_id") Long alimentoId) {}
