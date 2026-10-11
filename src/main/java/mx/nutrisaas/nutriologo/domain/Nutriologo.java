package mx.nutrisaas.nutriologo.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import mx.nutrisaas.usuario.domain.Usuario;

/** Perfil profesional de una cuenta con rol NUTRIOLOGO. Comparte la llave primaria con {@link Usuario}. */
@Entity
@Table(name = "nutriologos")
public class Nutriologo {

    @Id
    @Column(name = "usuario_id")
    private Long usuarioId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(name = "consultorio_id", nullable = false)
    private Long consultorioId;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(name = "primer_apellido", nullable = false, length = 100)
    private String primerApellido;

    @Column(name = "segundo_apellido", length = 100)
    private String segundoApellido;

    @Column(name = "cedula_profesional", length = 20)
    private String cedulaProfesional;

    @Column(length = 100)
    private String especialidad;

    @Column(name = "es_responsable", nullable = false)
    private boolean esResponsable;

    protected Nutriologo() {}

    public Nutriologo(
            Usuario usuario,
            Long consultorioId,
            String nombre,
            String primerApellido,
            String segundoApellido,
            boolean esResponsable) {
        this.usuario = usuario;
        this.consultorioId = consultorioId;
        this.nombre = nombre;
        this.primerApellido = primerApellido;
        this.segundoApellido = segundoApellido;
        this.esResponsable = esResponsable;
    }

    public void actualizarPerfil(
            String nombre, String primerApellido, String segundoApellido, String cedulaProfesional, String especialidad) {
        this.nombre = nombre;
        this.primerApellido = primerApellido;
        this.segundoApellido = segundoApellido;
        this.cedulaProfesional = cedulaProfesional;
        this.especialidad = especialidad;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public Usuario getUsuario() {
        return usuario;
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

    public String getCedulaProfesional() {
        return cedulaProfesional;
    }

    public String getEspecialidad() {
        return especialidad;
    }

    public boolean isEsResponsable() {
        return esResponsable;
    }

    public String nombreCompleto() {
        return segundoApellido == null || segundoApellido.isBlank()
                ? nombre + " " + primerApellido
                : nombre + " " + primerApellido + " " + segundoApellido;
    }
}
