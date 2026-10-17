package mx.nutrisaas.consultorio.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalTime;

/** Bloque de atención de un día de la semana (1 = lunes, ISO 8601). */
@Entity
@Table(name = "horarios_atencion")
public class HorarioAtencion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consultorio_id", nullable = false)
    private Long consultorioId;

    @Column(name = "dia_semana", nullable = false)
    private short diaSemana;

    @Column(name = "hora_inicio", nullable = false)
    private LocalTime horaInicio;

    @Column(name = "hora_fin", nullable = false)
    private LocalTime horaFin;

    protected HorarioAtencion() {}

    public HorarioAtencion(Long consultorioId, short diaSemana, LocalTime horaInicio, LocalTime horaFin) {
        this.consultorioId = consultorioId;
        this.diaSemana = diaSemana;
        this.horaInicio = horaInicio;
        this.horaFin = horaFin;
    }

    public short getDiaSemana() {
        return diaSemana;
    }

    public LocalTime getHoraInicio() {
        return horaInicio;
    }

    public LocalTime getHoraFin() {
        return horaFin;
    }

    /** Dos bloques se traslapan si comparten algún instante del mismo día. */
    public boolean seTraslapaCon(HorarioAtencion otro) {
        return diaSemana == otro.diaSemana && horaInicio.isBefore(otro.horaFin) && otro.horaInicio.isBefore(horaFin);
    }
}
