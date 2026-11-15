package mx.nutrisaas.usuario.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import mx.nutrisaas.usuario.domain.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByEmail(String email);

    /**
     * {@code SELECT … FOR NO KEY UPDATE}: dos inicios de sesión simultáneos de la misma cuenta se hacen cola en la
     * PRIMERA sentencia, antes de tomar cualquier otro bloqueo. Sin esto cada uno actualizaba la fila al final y se
     * producía un deadlock (HU-31, prueba de carga).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.email = :email")
    Optional<Usuario> findByEmailParaActualizar(String email);

    boolean existsByEmail(String email);
}
