package mx.nutrisaas.progreso.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Peso y medidas que el propio paciente captura desde la app; a lo más un registro por día. */
@Entity
@Table(name = "registros_progreso")
public class RegistroProgreso {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consultorio_id", nullable = false, updatable = false)
    private Long consultorioId;

    @Column(name = "paciente_id", nullable = false, updatable = false)
    private Long pacienteId;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(name = "peso_kg", nullable = false)
    private BigDecimal pesoKg;

    @Column(name = "cintura_cm")
    private BigDecimal cinturaCm;

    @Column(length = 255)
    private String notas;

    protected RegistroProgreso() {}

    public Long getId() {
        return id;
    }

    public BigDecimal getCinturaCm() {
        return cinturaCm;
    }

    public String getNotas() {
        return notas;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public BigDecimal getPesoKg() {
        return pesoKg;
    }
}
