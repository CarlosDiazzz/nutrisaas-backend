package mx.nutrisaas.agenda.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import mx.nutrisaas.shared.exception.ConflictoException;

/**
 * Cita de un paciente con un nutriólogo. Las reglas de estado viven aquí, no en el servicio.
 * El empalme entre citas del mismo nutriólogo lo garantiza la restricción {@code citas_sin_empalme}.
 */
@Entity
@Table(name = "citas")
public class Cita {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consultorio_id", nullable = false, updatable = false)
    private Long consultorioId;

    @Column(name = "paciente_id", nullable = false, updatable = false)
    private Long pacienteId;

    @Column(name = "nutriologo_id", nullable = false, updatable = false)
    private Long nutriologoId;

    @Column(nullable = false)
    private Instant inicio;

    @Column(nullable = false)
    private Instant fin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private EstadoCita estado = EstadoCita.PROGRAMADA;

    @Column(length = 255)
    private String motivo;

    @Column(name = "recordatorio_enviado_en")
    private Instant recordatorioEnviadoEn;

    protected Cita() {}

    public Cita(
            Long consultorioId, Long pacienteId, Long nutriologoId, Instant inicio, Instant fin, String motivo) {
        this.consultorioId = consultorioId;
        this.pacienteId = pacienteId;
        this.nutriologoId = nutriologoId;
        this.inicio = inicio;
        this.fin = fin;
        this.motivo = motivo;
    }

    /** Cambia de estado si la transición es válida; si no, responde 409. */
    public void cambiarEstado(EstadoCita nuevo) {
        if (!estado.puedePasarA(nuevo)) {
            throw new ConflictoException(
                    "No se puede cambiar una cita " + etiqueta(estado) + " a " + etiqueta(nuevo) + ".");
        }
        estado = nuevo;
    }

    /** Solo cambian inicio y fin; el recordatorio se reinicia para el nuevo horario. */
    public void reprogramar(Instant nuevoInicio, Instant nuevoFin) {
        if (!estado.estaPendiente()) {
            throw new ConflictoException("Solo se pueden reprogramar citas programadas o confirmadas.");
        }
        this.inicio = nuevoInicio;
        this.fin = nuevoFin;
        this.recordatorioEnviadoEn = null;
    }

    private static String etiqueta(EstadoCita estado) {
        return switch (estado) {
            case PROGRAMADA -> "programada";
            case CONFIRMADA -> "confirmada";
            case ATENDIDA -> "atendida";
            case CANCELADA -> "cancelada";
            case NO_ASISTIO -> "marcada como no asistió";
        };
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

    public Instant getInicio() {
        return inicio;
    }

    public Instant getFin() {
        return fin;
    }

    public EstadoCita getEstado() {
        return estado;
    }

    public String getMotivo() {
        return motivo;
    }

    public Instant getRecordatorioEnviadoEn() {
        return recordatorioEnviadoEn;
    }
}
