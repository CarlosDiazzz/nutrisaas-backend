package mx.nutrisaas.auth.mapper;

import mx.nutrisaas.admin.domain.Administrador;
import mx.nutrisaas.auth.dto.UsuarioResponse;
import mx.nutrisaas.consultorio.domain.Consultorio;
import mx.nutrisaas.nutriologo.domain.Nutriologo;
import mx.nutrisaas.shared.tenant.UsuarioAutenticado;
import mx.nutrisaas.usuario.domain.Usuario;
import org.springframework.stereotype.Component;

@Component
public class AuthMapper {

    public UsuarioResponse aResponse(Usuario usuario, Nutriologo nutriologo, Consultorio consultorio) {
        return new UsuarioResponse(
                usuario.getId(),
                usuario.getEmail(),
                usuario.getRol().name(),
                nutriologo.getNombre(),
                nutriologo.nombreCompleto(),
                new UsuarioResponse.ConsultorioResumen(
                        consultorio.getId(), consultorio.getNombre(), consultorio.getZonaHoraria()));
    }

    public UsuarioAutenticado aUsuarioAutenticado(Usuario usuario, Nutriologo nutriologo) {
        return new UsuarioAutenticado(
                usuario.getId(), usuario.getRol().name(), nutriologo.getConsultorioId(), nutriologo.getNombre());
    }

    /** El administrador pertenece a la plataforma, no a un consultorio: {@code consultorio} va vacío. */
    public UsuarioResponse aResponse(Usuario usuario, Administrador administrador) {
        return new UsuarioResponse(
                usuario.getId(),
                usuario.getEmail(),
                usuario.getRol().name(),
                administrador.getNombre(),
                administrador.nombreCompleto(),
                null);
    }

    public UsuarioAutenticado aUsuarioAutenticado(Usuario usuario, Administrador administrador) {
        return new UsuarioAutenticado(usuario.getId(), usuario.getRol().name(), null, administrador.getNombre());
    }
}
