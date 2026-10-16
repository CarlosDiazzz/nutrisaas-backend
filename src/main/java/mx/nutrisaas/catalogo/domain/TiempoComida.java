package mx.nutrisaas.catalogo.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** Tiempo de comida (desayuno, colación matutina, comida…). Catálogo global de solo lectura. */
@Entity
@Immutable
@Table(name = "tiempos_comida")
public class TiempoComida {

    @Id
    @Column(length = 20)
    private String codigo;

    @Column(nullable = false, length = 40)
    private String nombre;

    @Column(nullable = false)
    private short orden;

    protected TiempoComida() {}

    public String getCodigo() {
        return codigo;
    }

    public String getNombre() {
        return nombre;
    }

    public short getOrden() {
        return orden;
    }
}
