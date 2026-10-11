package mx.nutrisaas.paciente.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Alergia o intolerancia de un paciente (1FN: un renglón por sustancia). */
@Entity
@Table(name = "alergias_paciente")
public class AlergiaPaciente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consultorio_id", nullable = false, updatable = false)
    private Long consultorioId;

    @Column(name = "paciente_id", nullable = false, updatable = false)
    private Long pacienteId;

    @Column(nullable = false, length = 100)
    private String sustancia;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private TipoAlergia tipo;

    @Column(length = 255)
    private String observaciones;

    protected AlergiaPaciente() {}

    public AlergiaPaciente(
            Long consultorioId, Long pacienteId, String sustancia, TipoAlergia tipo, String observaciones) {
        this.consultorioId = consultorioId;
        this.pacienteId = pacienteId;
        this.sustancia = sustancia;
        this.tipo = tipo;
        this.observaciones = observaciones;
    }

    public Long getId() {
        return id;
    }

    public String getSustancia() {
        return sustancia;
    }

    public TipoAlergia getTipo() {
        return tipo;
    }

    public String getObservaciones() {
        return observaciones;
    }
}
