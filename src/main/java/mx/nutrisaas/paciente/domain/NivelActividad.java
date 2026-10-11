package mx.nutrisaas.paciente.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/** Catálogo de niveles de actividad física (FAO/OMS/UNU). Solo lectura. */
@Entity
@Table(name = "niveles_actividad")
public class NivelActividad {

    @Id
    @Column(length = 20)
    private String codigo;

    @Column(nullable = false, length = 100)
    private String descripcion;

    @Column(name = "factor_sugerido", nullable = false, precision = 3, scale = 2)
    private BigDecimal factorSugerido;

    @Column(nullable = false)
    private short orden;

    protected NivelActividad() {}

    public String getCodigo() {
        return codigo;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public BigDecimal getFactorSugerido() {
        return factorSugerido;
    }
}
