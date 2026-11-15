package mx.nutrisaas.usuario.service.impl;

import java.util.Locale;
import java.util.Optional;
import mx.nutrisaas.shared.exception.ConflictoException;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.usuario.domain.RolUsuario;
import mx.nutrisaas.usuario.domain.Usuario;
import mx.nutrisaas.usuario.repository.UsuarioRepository;
import mx.nutrisaas.usuario.service.UsuarioService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UsuarioServiceImpl implements UsuarioService {

    private final UsuarioRepository repositorio;
    private final PasswordEncoder codificador;

    public UsuarioServiceImpl(UsuarioRepository repositorio, PasswordEncoder codificador) {
        this.repositorio = repositorio;
        this.codificador = codificador;
    }

    @Override
    @Transactional
    public Usuario crear(String email, String contrasenaPlana, RolUsuario rol) {
        String emailNormalizado = normalizar(email);
        if (repositorio.existsByEmail(emailNormalizado)) {
            throw new ConflictoException("Ya existe una cuenta con este correo.");
        }
        return repositorio.save(new Usuario(emailNormalizado, codificador.encode(contrasenaPlana), rol));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Usuario> buscarPorEmail(String email) {
        return repositorio.findByEmail(normalizar(email));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Usuario> buscarPorEmailParaActualizar(String email) {
        return repositorio.findByEmailParaActualizar(normalizar(email));
    }

    @Override
    @Transactional(readOnly = true)
    public Usuario obtener(Long id) {
        return repositorio.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado."));
    }

    @Override
    @Transactional
    public void cambiarContrasena(Long id, String contrasenaPlana) {
        obtener(id).cambiarContrasena(codificador.encode(contrasenaPlana));
    }

    // La base exige correos en minúsculas (CHECK email = lower(email)).
    private static String normalizar(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
