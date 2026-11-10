package mx.nutrisaas.auth.service.impl;

import java.time.Duration;
import java.util.UUID;
import mx.nutrisaas.admin.domain.Administrador;
import mx.nutrisaas.admin.service.AdministradorService;
import mx.nutrisaas.auth.dto.LoginRequest;
import mx.nutrisaas.auth.dto.RegistroRequest;
import mx.nutrisaas.auth.dto.ResultadoSesion;
import mx.nutrisaas.auth.dto.SesionResponse;
import mx.nutrisaas.auth.dto.UsuarioResponse;
import mx.nutrisaas.auth.mapper.AuthMapper;
import mx.nutrisaas.auth.security.JwtService;
import mx.nutrisaas.auth.service.AuthService;
import mx.nutrisaas.auth.service.CredencialesService;
import mx.nutrisaas.auth.service.SesionService;
import mx.nutrisaas.consultorio.domain.Consultorio;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.nutriologo.domain.Nutriologo;
import mx.nutrisaas.nutriologo.service.NutriologoService;
import mx.nutrisaas.shared.bitacora.AccionBitacora;
import mx.nutrisaas.shared.bitacora.BitacoraService;
import mx.nutrisaas.shared.bitacora.ResultadoBitacora;
import mx.nutrisaas.shared.exception.NoAutenticadoException;
import mx.nutrisaas.shared.tenant.TenantContext;
import mx.nutrisaas.suscripciones.domain.ConsultorioSuspendidoException;
import mx.nutrisaas.suscripciones.service.SuscripcionService;
import mx.nutrisaas.usuario.domain.RolUsuario;
import mx.nutrisaas.usuario.domain.Usuario;
import mx.nutrisaas.usuario.service.UsuarioService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthServiceImpl implements AuthService {

    static final String MENSAJE_CREDENCIALES = "Correo o contraseña incorrectos.";
    private static final String TIPO_TOKEN = "Bearer";
    private static final String RECURSO_USUARIO = "USUARIO";

    private final UsuarioService usuarios;
    private final ConsultorioService consultorios;
    private final NutriologoService nutriologos;
    private final CredencialesService credenciales;
    private final SesionService sesiones;
    private final JwtService jwtService;
    private final BitacoraService bitacora;
    private final AuthMapper mapper;
    private final SuscripcionService suscripciones;
    private final AdministradorService administradores;
    private final String correoDeSoporte;
    private final Duration vigenciaRenovacion;

    public AuthServiceImpl(
            UsuarioService usuarios,
            ConsultorioService consultorios,
            NutriologoService nutriologos,
            CredencialesService credenciales,
            SesionService sesiones,
            JwtService jwtService,
            BitacoraService bitacora,
            AuthMapper mapper,
            SuscripcionService suscripciones,
            AdministradorService administradores,
            @Value("${nutrisaas.suscripcion.correo-soporte}") String correoDeSoporte,
            @Value("${nutrisaas.auth.renovacion-dias}") long diasDeRenovacion) {
        this.usuarios = usuarios;
        this.consultorios = consultorios;
        this.nutriologos = nutriologos;
        this.credenciales = credenciales;
        this.sesiones = sesiones;
        this.jwtService = jwtService;
        this.bitacora = bitacora;
        this.mapper = mapper;
        this.suscripciones = suscripciones;
        this.administradores = administradores;
        this.correoDeSoporte = correoDeSoporte;
        this.vigenciaRenovacion = Duration.ofDays(diasDeRenovacion);
    }

    @Override
    @Transactional
    public ResultadoSesion registrar(RegistroRequest solicitud) {
        Usuario usuario = usuarios.crear(solicitud.email(), solicitud.password(), RolUsuario.NUTRIOLOGO);
        Consultorio consultorio = consultorios.crear(solicitud.consultorio());
        // La prueba de 30 días se crea en la misma transacción: un consultorio nunca existe sin periodo.
        suscripciones.iniciarPrueba(consultorio);
        Nutriologo nutriologo = nutriologos.crearResponsable(
                usuario, consultorio.getId(), solicitud.nombre(), solicitud.primerApellido(), solicitud.segundoApellido());
        registrarLogin(ResultadoBitacora.EXITO, usuario.getId(), consultorio.getId());
        return abrirSesion(usuario, nutriologo, consultorio, UUID.randomUUID());
    }

    // El conteo de intentos fallidos debe conservarse aunque se lance la excepción de credenciales.
    @Override
    @Transactional(noRollbackFor = NoAutenticadoException.class)
    public ResultadoSesion iniciarSesion(LoginRequest solicitud) {
        var resultado = credenciales.verificar(
                solicitud.email(), solicitud.password(), usuario -> esDelPersonal(usuario.getRol()));
        Usuario usuario = resultado.usuario();
        if (usuario != null && usuario.getRol() == RolUsuario.ADMIN) {
            return iniciarSesionAdministrador(resultado);
        }
        Nutriologo nutriologo = usuario != null && usuario.getRol() == RolUsuario.NUTRIOLOGO
                ? nutriologos.obtenerPorUsuarioId(usuario.getId())
                : null;
        Long consultorioId = nutriologo == null ? null : nutriologo.getConsultorioId();
        Long usuarioId = usuario == null ? null : usuario.getId();

        if (!resultado.correctas() || nutriologo == null) {
            registrarLogin(ResultadoBitacora.FALLIDO, usuarioId, consultorioId);
            throw new NoAutenticadoException(MENSAJE_CREDENCIALES);
        }
        Consultorio consultorio = consultorios.obtener(consultorioId);
        if (consultorio.estaSuspendido()) {
            registrarLogin(ResultadoBitacora.DENEGADO, usuarioId, consultorioId);
            throw new ConsultorioSuspendidoException(correoDeSoporte);
        }
        credenciales.registrarAcceso(usuario);
        registrarLogin(ResultadoBitacora.EXITO, usuarioId, consultorioId);
        return abrirSesion(usuario, nutriologo, consultorio, UUID.randomUUID());
    }

    @Override
    @Transactional(noRollbackFor = NoAutenticadoException.class)
    public ResultadoSesion renovar(String tokenRenovacion) {
        var rotacion = sesiones.rotar(tokenRenovacion, usuario -> esDelPersonal(usuario.getRol()), vigenciaRenovacion);
        Usuario usuario = rotacion.usuario();
        if (usuario.getRol() == RolUsuario.ADMIN) {
            return respuestaAdministrador(usuario, administradores.obtenerPorUsuarioId(usuario.getId()), rotacion.tokenNuevo());
        }
        Nutriologo nutriologo = nutriologos.obtenerPorUsuarioId(usuario.getId());
        Consultorio consultorio = consultorios.obtener(nutriologo.getConsultorioId());
        if (consultorio.estaSuspendido()) {
            // La excepción revierte la rotación: el token no se consume, pero tampoco se renueva la sesión.
            throw new ConsultorioSuspendidoException(correoDeSoporte);
        }
        return respuesta(usuario, nutriologo, consultorio, rotacion.tokenNuevo());
    }

    @Override
    public void cerrarSesion(String tokenRenovacion) {
        sesiones.cerrar(tokenRenovacion);
    }

    @Override
    @Transactional(readOnly = true)
    public UsuarioResponse obtenerUsuarioActual() {
        Long usuarioId = TenantContext.usuarioIdActual();
        if (RolUsuario.ADMIN.name().equals(TenantContext.usuarioActual().rol())) {
            Administrador administrador = administradores.obtenerPorUsuarioId(usuarioId);
            return mapper.aResponse(administrador.getUsuario(), administrador);
        }
        Nutriologo nutriologo = nutriologos.obtenerPorUsuarioId(usuarioId);
        return mapper.aResponse(
                nutriologo.getUsuario(), nutriologo, consultorios.obtener(TenantContext.consultorioIdActual()));
    }

    private ResultadoSesion abrirSesion(Usuario usuario, Nutriologo nutriologo, Consultorio consultorio, UUID familia) {
        String tokenRenovacion = sesiones.emitir(usuario.getId(), familia, vigenciaRenovacion);
        return respuesta(usuario, nutriologo, consultorio, tokenRenovacion);
    }

    private ResultadoSesion respuesta(Usuario usuario, Nutriologo nutriologo, Consultorio consultorio, String tokenRenovacion) {
        SesionResponse sesion = new SesionResponse(
                jwtService.generar(mapper.aUsuarioAutenticado(usuario, nutriologo)),
                TIPO_TOKEN,
                jwtService.segundosDeVigencia(),
                mapper.aResponse(usuario, nutriologo, consultorio));
        return new ResultadoSesion(sesion, tokenRenovacion);
    }

    /** El inicio de sesión web lo comparten el personal del consultorio y los administradores de la plataforma. */
    private static boolean esDelPersonal(RolUsuario rol) {
        return rol == RolUsuario.NUTRIOLOGO || rol == RolUsuario.ADMIN;
    }

    /** El administrador no tiene consultorio: su JWT no lleva {@code consultorioId} y su inicio queda como ADMIN_LOGIN. */
    private ResultadoSesion iniciarSesionAdministrador(CredencialesService.Resultado resultado) {
        Usuario usuario = resultado.usuario();
        if (!resultado.correctas()) {
            registrarLoginAdministrador(ResultadoBitacora.FALLIDO, usuario.getId());
            throw new NoAutenticadoException(MENSAJE_CREDENCIALES);
        }
        Administrador administrador = administradores.obtenerPorUsuarioId(usuario.getId());
        credenciales.registrarAcceso(usuario);
        registrarLoginAdministrador(ResultadoBitacora.EXITO, usuario.getId());
        String tokenRenovacion = sesiones.emitir(usuario.getId(), UUID.randomUUID(), vigenciaRenovacion);
        return respuestaAdministrador(usuario, administrador, tokenRenovacion);
    }

    private ResultadoSesion respuestaAdministrador(Usuario usuario, Administrador administrador, String tokenRenovacion) {
        SesionResponse sesion = new SesionResponse(
                jwtService.generar(mapper.aUsuarioAutenticado(usuario, administrador)),
                TIPO_TOKEN,
                jwtService.segundosDeVigencia(),
                mapper.aResponse(usuario, administrador));
        return new ResultadoSesion(sesion, tokenRenovacion);
    }

    private void registrarLoginAdministrador(ResultadoBitacora resultado, Long usuarioId) {
        bitacora.registrar(AccionBitacora.ADMIN_LOGIN, resultado, usuarioId, null, RECURSO_USUARIO, usuarioId);
    }

    private void registrarLogin(ResultadoBitacora resultado, Long usuarioId, Long consultorioId) {
        bitacora.registrar(AccionBitacora.LOGIN, resultado, usuarioId, consultorioId, RECURSO_USUARIO, usuarioId);
    }
}
