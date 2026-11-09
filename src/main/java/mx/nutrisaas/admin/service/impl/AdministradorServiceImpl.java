package mx.nutrisaas.admin.service.impl;

import mx.nutrisaas.admin.domain.Administrador;
import mx.nutrisaas.admin.repository.AdministradorRepository;
import mx.nutrisaas.admin.service.AdministradorService;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.exception.SolicitudInvalidaException;
import mx.nutrisaas.usuario.domain.RolUsuario;
import mx.nutrisaas.usuario.domain.Usuario;
import mx.nutrisaas.usuario.service.UsuarioService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdministradorServiceImpl implements AdministradorService {

    private final AdministradorRepository administradores;
    private final UsuarioService usuarios;

    public AdministradorServiceImpl(AdministradorRepository administradores, UsuarioService usuarios) {
        this.administradores = administradores;
        this.usuarios = usuarios;
    }

    @Override
    @Transactional
    public Administrador crear(
            String email, String contrasena, String nombre, String primerApellido, String segundoApellido) {
        if (contrasena == null || contrasena.length() < LONGITUD_MINIMA_CONTRASENA) {
            throw new SolicitudInvalidaException(
                    "La contraseña de un administrador debe tener al menos %d caracteres."
                            .formatted(LONGITUD_MINIMA_CONTRASENA));
        }
        Usuario usuario = usuarios.crear(email, contrasena, RolUsuario.ADMIN);
        return administradores.save(new Administrador(usuario, nombre, primerApellido, segundoApellido));
    }

    @Override
    @Transactional(readOnly = true)
    public Administrador obtenerPorUsuarioId(Long usuarioId) {
        return administradores
                .findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Administrador no encontrado."));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existeAlguno() {
        return administradores.count() > 0;
    }
}
