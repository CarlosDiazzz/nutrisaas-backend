package mx.nutrisaas.catalogo.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** Unidad de medida de una porción (pieza, taza, cucharadita…). Catálogo global de solo lectura. */
@Entity
@Immutable
@Table(name = "unidades_medida")
public class UnidadMedida {

    @Id
    private Short id;

    @Column(nullable = false, length = 40)
    private String nombre;

    @Column(nullable = false, length = 10)
    private String abreviatura;

    protected UnidadMedida() {}

    public Short getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public String getAbreviatura() {
        return abreviatura;
    }
}
