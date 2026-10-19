package mx.nutrisaas.invitaciones.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import mx.nutrisaas.auth.dto.SesionMovilResponse;
import mx.nutrisaas.auth.service.AuthMovilService;
import mx.nutrisaas.auth.service.SesionService;
import mx.nutrisaas.invitaciones.domain.Invitacion;
import mx.nutrisaas.invitaciones.dto.ActivarCuentaRequest;
import mx.nutrisaas.invitaciones.repository.InvitacionRepository;
import mx.nutrisaas.invitaciones.service.ActivacionService;
import mx.nutrisaas.invitaciones.service.CodigoInvitacion;
import mx.nutrisaas.invitaciones.service.LimitadorActivaciones;
import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.paciente.service.CuentaPacienteService;
import mx.nutrisaas.shared.bitacora.AccionBitacora;
import mx.nutrisaas.shared.bitacora.BitacoraService;
import mx.nutrisaas.shared.bitacora.ResultadoBitacora;
import mx.nutrisaas.shared.exception.ConflictoException;
import mx.nutrisaas.shared.exception.SolicitudInvalidaException;
import mx.nutrisaas.usuario.domain.RolUsuario;
import mx.nutrisaas.usuario.domain.Usuario;
import mx.nutrisaas.usuario.service.UsuarioService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ActivacionServiceImpl implements ActivacionService {

    static final String MENSAJE_CODIGO_INVALIDO = "El código no es válido o ya venció.";
    private static final String RECURSO = "USUARIO";

    private final InvitacionRepository invitaciones;
    private final UsuarioService usuarios;
    private final CuentaPacienteService cuentas;
    private final SesionService sesiones;
    private final AuthMovilService authMovil;
    private final LimitadorActivaciones limitador;
    private final BitacoraService bitacora;
    private final Clock reloj;

    public ActivacionServiceImpl(
            InvitacionRepository invitaciones,
            UsuarioService usuarios,
            CuentaPacienteService cuentas,
            SesionService sesiones,
            AuthMovilService authMovil,
            LimitadorActivaciones limitador,
            BitacoraService bitacora,
            Clock reloj) {
        this.invitaciones = invitaciones;
        this.usuarios = usuarios;
        this.cuentas = cuentas;
        this.sesiones = sesiones;
        this.authMovil = authMovil;
        this.limitador = limitador;
        this.bitacora = bitacora;
        this.reloj = reloj;
    }

    // Los fallos se cuentan en el limitador (memoria), no en la transacción, que se revierte al responder 400.
    @Override
    @Transactional
    public SesionMovilResponse activar(ActivarCuentaRequest solicitud, String ip) {
        limitador.verificarDisponible(ip);
        Instant ahora = reloj.instant();
        String email = solicitud.email().trim().toLowerCase(Locale.ROOT);
        Invitacion invitacion = invitaciones
                .buscarParaActualizar(CodigoInvitacion.hash(CodigoInvitacion.normalizar(solicitud.codigo())))
                .filter(i -> i.estaVigente(ahora) && i.getEmail().equals(email))
                .orElse(null);
        Paciente paciente = invitacion == null
                ? null
                : cuentas.obtener(invitacion.getConsultorioId(), invitacion.getPacienteId());
        if (paciente == null || !paciente.estaActivo()) {
            limitador.registrarFallo(ip);
            bitacora.registrar(AccionBitacora.ACTIVAR_CUENTA_PACIENTE, ResultadoBitacora.FALLIDO, null, null, RECURSO, null);
            throw new SolicitudInvalidaException(MENSAJE_CODIGO_INVALIDO);
        }

        // Se marca antes de restablecer: la revocación masiva de sesiones limpia el contexto de persistencia.
        invitacion.aceptar(ahora);
        Usuario usuario = paciente.getUsuarioId() == null
                ? crearCuenta(email, solicitud.password(), paciente)
                : restablecerContrasena(paciente.getUsuarioId(), solicitud.password());
        bitacora.registrarAlConfirmar(
                AccionBitacora.ACTIVAR_CUENTA_PACIENTE,
                ResultadoBitacora.EXITO,
                usuario.getId(),
                paciente.getConsultorioId(),
                RECURSO,
                usuario.getId());
        return authMovil.abrirSesion(usuario, paciente);
    }

    private Usuario crearCuenta(String email, String contrasena, Paciente paciente) {
        // Entre invitar y activar el correo pudo registrarse en otra cuenta.
        if (usuarios.buscarPorEmail(email).isPresent()) {
            throw new ConflictoException(InvitacionServiceImpl.MENSAJE_CORREO_EN_USO);
        }
        Usuario usuario = usuarios.crear(email, contrasena, RolUsuario.PACIENTE);
        cuentas.vincular(paciente.getConsultorioId(), paciente.getId(), usuario.getId());
        return usuario;
    }

    /** "Olvidé mi contraseña": cambia la contraseña y cierra todas las sesiones anteriores del paciente. */
    private Usuario restablecerContrasena(Long usuarioId, String contrasena) {
        usuarios.cambiarContrasena(usuarioId, contrasena);
        sesiones.revocarTodas(usuarioId);
        return usuarios.obtener(usuarioId);
    }
}
