package mx.nutrisaas.consulta.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/** Atención de un paciente. Siempre lleva una {@link Medicion}. */
@Entity
@Table(name = "consultas")
public class Consulta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consultorio_id", nullable = false, updatable = false)
    private Long consultorioId;

    @Column(name = "paciente_id", nullable = false, updatable = false)
    private Long pacienteId;

    @Column(name = "nutriologo_id", nullable = false, updatable = false)
    private Long nutriologoId;

    @Column(name = "cita_id", updatable = false)
    private Long citaId;

    @Column(nullable = false, updatable = false)
    private Instant fecha;

    @Column(length = 255)
    private String motivo;

    private String notas;

    @OneToOne(mappedBy = "consulta", cascade = CascadeType.ALL, fetch = FetchType.LAZY, optional = false)
    private Medicion medicion;

    protected Consulta() {}

    public Consulta(
            Long consultorioId,
            Long pacienteId,
            Long nutriologoId,
            Long citaId,
            Instant fecha,
            String motivo,
            String notas) {
        this.consultorioId = consultorioId;
        this.pacienteId = pacienteId;
        this.nutriologoId = nutriologoId;
        this.citaId = citaId;
        this.fecha = fecha;
        this.motivo = motivo;
        this.notas = notas;
    }

    public void asignarMedicion(Medicion medicion) {
        this.medicion = medicion;
    }

    public Long getId() {
        return id;
    }

    public Long getConsultorioId() {
        return consultorioId;
    }

    public Long getPacienteId() {
        return pacienteId;
    }

    public Long getNutriologoId() {
        return nutriologoId;
    }

    public Long getCitaId() {
        return citaId;
    }

    public Instant getFecha() {
        return fecha;
    }

    public String getMotivo() {
        return motivo;
    }

    public String getNotas() {
        return notas;
    }

    public Medicion getMedicion() {
        return medicion;
    }
}
