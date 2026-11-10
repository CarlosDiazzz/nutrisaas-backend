package mx.nutrisaas.consultorio.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Inquilino (tenant) del SaaS. */
@Entity
@Table(name = "consultorios")
public class Consultorio {

    private static final String ZONA_HORARIA_INICIAL = "America/Mexico_City";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String nombre;

    @Column(length = 10)
    private String telefono;

    private String direccion;

    @Column(name = "zona_horaria", nullable = false, length = 40)
    private String zonaHoraria = ZONA_HORARIA_INICIAL;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoConsultorio estado = EstadoConsultorio.ACTIVO;

    protected Consultorio() {}

    public Consultorio(String nombre) {
        this.nombre = nombre;
    }

    public void actualizar(String nombre, String telefono, String direccion, String zonaHoraria) {
        this.nombre = nombre;
        this.telefono = telefono;
        this.direccion = direccion;
        this.zonaHoraria = zonaHoraria;
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public String getTelefono() {
        return telefono;
    }

    public String getDireccion() {
        return direccion;
    }

    public String getZonaHoraria() {
        return zonaHoraria;
    }

    public EstadoConsultorio getEstado() {
        return estado;
    }

    /** Un consultorio suspendido no se borra: su personal pierde el acceso y los pacientes siguen usando la app. */
    public void suspender() {
        this.estado = EstadoConsultorio.SUSPENDIDO;
    }

    public void reactivar() {
        this.estado = EstadoConsultorio.ACTIVO;
    }

    public boolean estaSuspendido() {
        return estado == EstadoConsultorio.SUSPENDIDO;
    }
}
