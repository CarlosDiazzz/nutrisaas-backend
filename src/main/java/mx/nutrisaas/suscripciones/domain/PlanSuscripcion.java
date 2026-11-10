package mx.nutrisaas.suscripciones.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/** Plan del catálogo de suscripciones. Un límite {@code null} significa ilimitado. */
@Entity
@Table(name = "planes_suscripcion")
public class PlanSuscripcion {

    public static final String NOMBRE_PRUEBA = "Profesional";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Short id;

    @Column(nullable = false, length = 60)
    private String nombre;

    @Column(name = "precio_mensual", nullable = false)
    private BigDecimal precioMensual;

    @Column(name = "max_pacientes")
    private Integer maxPacientes;

    @Column(name = "max_nutriologos")
    private Integer maxNutriologos;

    @Column(nullable = false)
    private boolean activo = true;

    protected PlanSuscripcion() {}

    public PlanSuscripcion(String nombre, BigDecimal precioMensual, Integer maxPacientes, Integer maxNutriologos) {
        this.nombre = nombre;
        this.precioMensual = precioMensual;
        this.maxPacientes = maxPacientes;
        this.maxNutriologos = maxNutriologos;
    }

    /** El precio nuevo solo aplica a los periodos futuros: los existentes conservan su precio pactado. */
    public void actualizar(String nombre, BigDecimal precioMensual, Integer maxPacientes, Integer maxNutriologos, boolean activo) {
        this.nombre = nombre;
        this.precioMensual = precioMensual;
        this.maxPacientes = maxPacientes;
        this.maxNutriologos = maxNutriologos;
        this.activo = activo;
    }

    public Short getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public BigDecimal getPrecioMensual() {
        return precioMensual;
    }

    public Integer getMaxPacientes() {
        return maxPacientes;
    }

    public Integer getMaxNutriologos() {
        return maxNutriologos;
    }

    public boolean estaActivo() {
        return activo;
    }
}
