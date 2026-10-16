package mx.nutrisaas.catalogo.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** Grupo de alimentos del SMAE (verduras, frutas, cereales…). Catálogo global de solo lectura. */
@Entity
@Immutable
@Table(name = "grupos_alimento")
public class GrupoAlimento {

    @Id
    private Short id;

    @Column(nullable = false, length = 60)
    private String nombre;

    @Column(nullable = false)
    private short orden;

    protected GrupoAlimento() {}

    public Short getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public short getOrden() {
        return orden;
    }
}
