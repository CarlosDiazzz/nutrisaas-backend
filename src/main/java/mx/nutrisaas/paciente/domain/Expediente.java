package mx.nutrisaas.paciente.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/** Datos clínicos del paciente. Comparte la llave primaria con {@link Paciente} (relación 1:1). */
@Entity
@Table(name = "expedientes")
public class Expediente {

    @Id
    @Column(name = "paciente_id")
    private Long pacienteId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "paciente_id")
    private Paciente paciente;

    @Column(name = "consultorio_id", nullable = false, updatable = false)
    private Long consultorioId;

    @Column(name = "antecedentes_heredofamiliares")
    private String antecedentesHeredofamiliares;

    @Column(name = "antecedentes_patologicos")
    private String antecedentesPatologicos;

    private String medicamentos;

    @Column(name = "habitos_alimentarios")
    private String habitosAlimentarios;

    @Column(name = "nivel_actividad", length = 20)
    private String nivelActividad;

    @Column(length = 255)
    private String objetivo;

    protected Expediente() {}

    /** Expediente vacío, que se crea junto con el paciente. */
    public Expediente(Paciente paciente) {
        this.paciente = paciente;
        this.consultorioId = paciente.getConsultorioId();
    }

    public void actualizar(
            String antecedentesHeredofamiliares,
            String antecedentesPatologicos,
            String medicamentos,
            String habitosAlimentarios,
            String nivelActividad,
            String objetivo) {
        this.antecedentesHeredofamiliares = antecedentesHeredofamiliares;
        this.antecedentesPatologicos = antecedentesPatologicos;
        this.medicamentos = medicamentos;
        this.habitosAlimentarios = habitosAlimentarios;
        this.nivelActividad = nivelActividad;
        this.objetivo = objetivo;
    }

    public Long getPacienteId() {
        return pacienteId;
    }

    public String getAntecedentesHeredofamiliares() {
        return antecedentesHeredofamiliares;
    }

    public String getAntecedentesPatologicos() {
        return antecedentesPatologicos;
    }

    public String getMedicamentos() {
        return medicamentos;
    }

    public String getHabitosAlimentarios() {
        return habitosAlimentarios;
    }

    public String getNivelActividad() {
        return nivelActividad;
    }

    public String getObjetivo() {
        return objetivo;
    }
}
