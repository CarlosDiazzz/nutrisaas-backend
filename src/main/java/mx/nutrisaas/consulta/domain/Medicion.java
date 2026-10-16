package mx.nutrisaas.consulta.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import mx.nutrisaas.calculos.dominio.CalculadoraImc;
import mx.nutrisaas.calculos.dominio.Imc;

/** Medidas corporales de una consulta (relación 1:1 con llave primaria compartida). El IMC se calcula. */
@Entity
@Table(name = "mediciones")
public class Medicion {

    @Id
    @Column(name = "consulta_id")
    private Long consultaId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "consulta_id")
    private Consulta consulta;

    @Column(name = "consultorio_id", nullable = false, updatable = false)
    private Long consultorioId;

    @Column(name = "peso_kg", nullable = false, precision = 5, scale = 2)
    private BigDecimal pesoKg;

    @Column(name = "talla_cm", nullable = false, precision = 4, scale = 1)
    private BigDecimal tallaCm;

    @Column(name = "cintura_cm", precision = 4, scale = 1)
    private BigDecimal cinturaCm;

    @Column(name = "cadera_cm", precision = 4, scale = 1)
    private BigDecimal caderaCm;

    @Column(name = "porcentaje_grasa", precision = 4, scale = 1)
    private BigDecimal porcentajeGrasa;

    protected Medicion() {}

    public Medicion(
            Consulta consulta,
            BigDecimal pesoKg,
            BigDecimal tallaCm,
            BigDecimal cinturaCm,
            BigDecimal caderaCm,
            BigDecimal porcentajeGrasa) {
        this.consulta = consulta;
        this.consultorioId = consulta.getConsultorioId();
        this.pesoKg = pesoKg;
        this.tallaCm = tallaCm;
        this.cinturaCm = cinturaCm;
        this.caderaCm = caderaCm;
        this.porcentajeGrasa = porcentajeGrasa;
    }

    public Imc imc() {
        return CalculadoraImc.calcular(pesoKg, tallaCm);
    }

    public BigDecimal getPesoKg() {
        return pesoKg;
    }

    public BigDecimal getTallaCm() {
        return tallaCm;
    }

    public BigDecimal getCinturaCm() {
        return cinturaCm;
    }

    public BigDecimal getCaderaCm() {
        return caderaCm;
    }

    public BigDecimal getPorcentajeGrasa() {
        return porcentajeGrasa;
    }
}
