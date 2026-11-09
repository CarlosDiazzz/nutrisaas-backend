package mx.nutrisaas.paciente.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import mx.nutrisaas.calculos.dominio.CalculadoraEdad;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Persona atendida en un consultorio. No se borra: la baja es lógica ({@code fechaBaja}),
 * porque el historial clínico debe conservarse (NOM-004).
 */
@Entity
@Table(name = "pacientes")
public class Paciente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consultorio_id", nullable = false, updatable = false)
    private Long consultorioId;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(name = "primer_apellido", nullable = false, length = 100)
    private String primerApellido;

    @Column(name = "segundo_apellido", length = 100)
    private String segundoApellido;

    @Column(name = "fecha_nacimiento", nullable = false)
    private LocalDate fechaNacimiento;

    // Sexo biológico (F o M): lo usan las ecuaciones de gasto energético del Sprint 2.
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 1)
    private String sexo;

    @Column(length = 10)
    private String telefono;

    @Column(name = "email_contacto", length = 150)
    private String emailContacto;

    // Cuenta de la app móvil; nula hasta que el paciente activa su invitación.
    @Column(name = "usuario_id")
    private Long usuarioId;

    @Column(name = "fecha_baja")
    private Instant fechaBaja;

    protected Paciente() {}

    public Paciente(
            Long consultorioId,
            String nombre,
            String primerApellido,
            String segundoApellido,
            LocalDate fechaNacimiento,
            String sexo,
            String telefono,
            String emailContacto) {
        this.consultorioId = consultorioId;
        actualizarDatos(nombre, primerApellido, segundoApellido, fechaNacimiento, sexo, telefono, emailContacto);
    }

    public void actualizarDatos(
            String nombre,
            String primerApellido,
            String segundoApellido,
            LocalDate fechaNacimiento,
            String sexo,
            String telefono,
            String emailContacto) {
        this.nombre = nombre;
        this.primerApellido = primerApellido;
        this.segundoApellido = segundoApellido;
        this.fechaNacimiento = fechaNacimiento;
        this.sexo = sexo;
        this.telefono = telefono;
        this.emailContacto = emailContacto;
    }

    public void darDeBaja(Instant ahora) {
        if (fechaBaja == null) {
            fechaBaja = ahora;
        }
    }

    public void vincularCuenta(Long usuarioId) {
        this.usuarioId = usuarioId;
    }

    public boolean estaActivo() {
        return fechaBaja == null;
    }

    /** La edad no se guarda: se calcula con la fecha de nacimiento. */
    public int edadAl(LocalDate hoy) {
        return CalculadoraEdad.aniosCumplidos(fechaNacimiento, hoy);
    }

    public String nombreCompleto() {
        return segundoApellido == null || segundoApellido.isBlank()
                ? nombre + " " + primerApellido
                : nombre + " " + primerApellido + " " + segundoApellido;
    }

    public Long getId() {
        return id;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public Long getConsultorioId() {
        return consultorioId;
    }

    public String getNombre() {
        return nombre;
    }

    public String getPrimerApellido() {
        return primerApellido;
    }

    public String getSegundoApellido() {
        return segundoApellido;
    }

    public LocalDate getFechaNacimiento() {
        return fechaNacimiento;
    }

    public String getSexo() {
        return sexo;
    }

    public String getTelefono() {
        return telefono;
    }

    public String getEmailContacto() {
        return emailContacto;
    }

    public Instant getFechaBaja() {
        return fechaBaja;
    }
}
