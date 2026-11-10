package mx.nutrisaas.admin.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import mx.nutrisaas.usuario.domain.Usuario;

/** Perfil de una cuenta con rol ADMIN (la plataforma, no un consultorio). Comparte la llave primaria con {@link Usuario}. */
@Entity
@Table(name = "administradores")
public class Administrador {

    @Id
    @Column(name = "usuario_id")
    private Long usuarioId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(name = "primer_apellido", nullable = false, length = 100)
    private String primerApellido;

    @Column(name = "segundo_apellido", length = 100)
    private String segundoApellido;

    protected Administrador() {}

    public Administrador(Usuario usuario, String nombre, String primerApellido, String segundoApellido) {
        this.usuario = usuario;
        this.nombre = nombre;
        this.primerApellido = primerApellido;
        this.segundoApellido = segundoApellido;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public String getNombre() {
        return nombre;
    }

    public String nombreCompleto() {
        return segundoApellido == null || segundoApellido.isBlank()
                ? nombre + " " + primerApellido
                : nombre + " " + primerApellido + " " + segundoApellido;
    }
}
