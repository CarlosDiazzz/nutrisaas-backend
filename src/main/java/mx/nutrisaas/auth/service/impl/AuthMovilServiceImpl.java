package mx.nutrisaas.auth.service.impl;

import java.time.Duration;
import java.util.UUID;
import mx.nutrisaas.auth.dto.LoginMovilRequest;
import mx.nutrisaas.auth.dto.SesionMovilResponse;
import mx.nutrisaas.auth.security.JwtService;
import mx.nutrisaas.auth.service.AuthMovilService;
import mx.nutrisaas.auth.service.CredencialesService;
import mx.nutrisaas.auth.service.SesionService;
import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.paciente.service.CuentaPacienteService;
import mx.nutrisaas.shared.bitacora.AccionBitacora;
import mx.nutrisaas.shared.bitacora.BitacoraService;
import mx.nutrisaas.shared.bitacora.ResultadoBitacora;
import mx.nutrisaas.shared.exception.NoAutenticadoException;
import mx.nutrisaas.shared.exception.RolNoPermitidoException;
import mx.nutrisaas.shared.tenant.UsuarioAutenticado;
import mx.nutrisaas.usuario.domain.RolUsuario;
import mx.nutrisaas.usuario.domain.Usuario;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthMovilServiceImpl implements AuthMovilService {

    static final String MENSAJE_SOLO_PACIENTES =
            "Esta aplicación es para pacientes; ingresa a NutriSaaS desde la web.";
    private static final String RECURSO_USUARIO = "USUARIO";

    private final CredencialesService credenciales;
    private final SesionService sesiones;
    private final CuentaPacienteService cuentas;
    private final JwtService jwtService;
    private final BitacoraService bitacora;
    private final Duration vigenciaRenovacion;

    public AuthMovilServiceImpl(
            CredencialesService credenciales,
            SesionService sesiones,
            CuentaPacienteService cuentas,
            JwtService jwtService,
            BitacoraService bitacora,
            @Value("${nutrisaas.auth.movil.refresh-dias}") long diasDeRenovacion) {
        this.credenciales = credenciales;
        this.sesiones = sesiones;
        this.cuentas = cuentas;
        this.jwtService = jwtService;
        this.bitacora = bitacora;
        this.vigenciaRenovacion = Duration.ofDays(diasDeRenovacion);
    }

    // El conteo de intentos fallidos debe conservarse aunque se lance la excepción de credenciales.
    @Override
    @Transactional(noRollbackFor = {NoAutenticadoException.class, RolNoPermitidoException.class})
    public SesionMovilResponse iniciarSesion(LoginMovilRequest solicitud) {
        var resultado = credenciales.verificar(solicitud.email(), solicitud.password(), usuario -> true);
        Usuario usuario = resultado.usuario();
        if (!resultado.correctas()) {
            registrar(ResultadoBitacora.FALLIDO, usuario, null);
            throw new NoAutenticadoException(AuthServiceImpl.MENSAJE_CREDENCIALES);
        }
        if (usuario.getRol() != RolUsuario.PACIENTE) {
            registrar(ResultadoBitacora.DENEGADO, usuario, null);
            throw new RolNoPermitidoException(MENSAJE_SOLO_PACIENTES);
        }
        // Una cuenta sin paciente activo (por ejemplo, tras la baja) no entra: se responde igual que ante una contraseña mala.
        Paciente paciente = cuentas.buscarPorCuenta(usuario.getId()).filter(Paciente::estaActivo).orElse(null);
        if (paciente == null) {
            registrar(ResultadoBitacora.FALLIDO, usuario, null);
            throw new NoAutenticadoException(AuthServiceImpl.MENSAJE_CREDENCIALES);
        }
        credenciales.registrarAcceso(usuario);
        registrar(ResultadoBitacora.EXITO, usuario, paciente);
        return abrirSesion(usuario, paciente);
    }

    @Override
    @Transactional(noRollbackFor = NoAutenticadoException.class)
    public SesionMovilResponse renovar(String tokenRenovacion) {
        var rotacion = sesiones.rotar(
                tokenRenovacion, usuario -> usuario.getRol() == RolUsuario.PACIENTE, vigenciaRenovacion);
        Paciente paciente = cuentas.buscarPorCuenta(rotacion.usuario().getId())
                .filter(Paciente::estaActivo)
                .orElseThrow(() -> new NoAutenticadoException(SesionServiceImpl.MENSAJE_SESION_EXPIRADA));
        return respuesta(rotacion.usuario(), paciente, rotacion.tokenNuevo());
    }

    @Override
    public void cerrarSesion(String tokenRenovacion) {
        sesiones.cerrar(tokenRenovacion);
    }

    @Override
    @Transactional
    public SesionMovilResponse abrirSesion(Usuario usuario, Paciente paciente) {
        return respuesta(usuario, paciente, sesiones.emitir(usuario.getId(), UUID.randomUUID(), vigenciaRenovacion));
    }

    private SesionMovilResponse respuesta(Usuario usuario, Paciente paciente, String tokenRenovacion) {
        var autenticado = new UsuarioAutenticado(
                usuario.getId(), RolUsuario.PACIENTE.name(), paciente.getConsultorioId(), paciente.getNombre(), paciente.getId());
        return new SesionMovilResponse(jwtService.generar(autenticado), tokenRenovacion, jwtService.segundosDeVigencia());
    }

    private void registrar(ResultadoBitacora resultado, Usuario usuario, Paciente paciente) {
        Long usuarioId = usuario == null ? null : usuario.getId();
        Long consultorioId = paciente == null ? null : paciente.getConsultorioId();
        bitacora.registrar(AccionBitacora.LOGIN_MOVIL, resultado, usuarioId, consultorioId, RECURSO_USUARIO, usuarioId);
    }
}
