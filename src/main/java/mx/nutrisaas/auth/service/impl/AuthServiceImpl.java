package mx.nutrisaas.auth.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import mx.nutrisaas.auth.domain.RefreshToken;
import mx.nutrisaas.auth.dto.LoginRequest;
import mx.nutrisaas.auth.dto.RegistroRequest;
import mx.nutrisaas.auth.dto.ResultadoSesion;
import mx.nutrisaas.auth.dto.SesionResponse;
import mx.nutrisaas.auth.dto.UsuarioResponse;
import mx.nutrisaas.auth.mapper.AuthMapper;
import mx.nutrisaas.auth.repository.RefreshTokenRepository;
import mx.nutrisaas.auth.security.JwtService;
import mx.nutrisaas.auth.security.TokenRenovacion;
import mx.nutrisaas.auth.service.AuthService;
import mx.nutrisaas.consultorio.domain.Consultorio;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.nutriologo.domain.Nutriologo;
import mx.nutrisaas.nutriologo.service.NutriologoService;
import mx.nutrisaas.shared.bitacora.AccionBitacora;
import mx.nutrisaas.shared.bitacora.BitacoraService;
import mx.nutrisaas.shared.bitacora.ResultadoBitacora;
import mx.nutrisaas.shared.exception.NoAutenticadoException;
import mx.nutrisaas.shared.tenant.TenantContext;
import mx.nutrisaas.shared.tenant.UsuarioAutenticado;
import mx.nutrisaas.usuario.domain.RolUsuario;
import mx.nutrisaas.usuario.domain.Usuario;
import mx.nutrisaas.usuario.service.UsuarioService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthServiceImpl implements AuthService {

    static final String MENSAJE_CREDENCIALES = "Correo o contraseña incorrectos.";
    static final String MENSAJE_SESION_EXPIRADA = "Tu sesión expiró. Inicia sesión de nuevo.";
    private static final String TIPO_TOKEN = "Bearer";
    private static final String RECURSO_USUARIO = "USUARIO";

    private final UsuarioService usuarios;
    private final ConsultorioService consultorios;
    private final NutriologoService nutriologos;
    private final RefreshTokenRepository tokensDeRenovacion;
    private final JwtService jwtService;
    private final PasswordEncoder codificador;
    private final BitacoraService bitacora;
    private final AuthMapper mapper;
    private final Clock reloj;
    private final Duration vigenciaRenovacion;
    private final int maximoIntentosFallidos;
    private final Duration duracionBloqueo;
    private final String hashFicticio;

    public AuthServiceImpl(
            UsuarioService usuarios,
            ConsultorioService consultorios,
            NutriologoService nutriologos,
            RefreshTokenRepository tokensDeRenovacion,
            JwtService jwtService,
            PasswordEncoder codificador,
            BitacoraService bitacora,
            AuthMapper mapper,
            Clock reloj,
            @Value("${nutrisaas.auth.renovacion-dias}") long diasDeRenovacion,
            @Value("${nutrisaas.auth.max-intentos-fallidos}") int maximoIntentosFallidos,
            @Value("${nutrisaas.auth.minutos-de-bloqueo}") long minutosDeBloqueo) {
        this.usuarios = usuarios;
        this.consultorios = consultorios;
        this.nutriologos = nutriologos;
        this.tokensDeRenovacion = tokensDeRenovacion;
        this.jwtService = jwtService;
        this.codificador = codificador;
        this.bitacora = bitacora;
        this.mapper = mapper;
        this.reloj = reloj;
        this.vigenciaRenovacion = Duration.ofDays(diasDeRenovacion);
        this.maximoIntentosFallidos = maximoIntentosFallidos;
        this.duracionBloqueo = Duration.ofMinutes(minutosDeBloqueo);
        // Se compara contra este hash cuando el correo no existe, para que tarde lo mismo que un correo real.
        this.hashFicticio = codificador.encode(UUID.randomUUID().toString());
    }

    @Override
    @Transactional
    public ResultadoSesion registrar(RegistroRequest solicitud) {
        Usuario usuario = usuarios.crear(solicitud.email(), solicitud.password(), RolUsuario.NUTRIOLOGO);
        Consultorio consultorio = consultorios.crear(solicitud.consultorio());
        Nutriologo nutriologo = nutriologos.crearResponsable(
                usuario, consultorio.getId(), solicitud.nombre(), solicitud.primerApellido(), solicitud.segundoApellido());
        registrarLogin(ResultadoBitacora.EXITO, usuario.getId(), consultorio.getId());
        return abrirSesion(usuario, nutriologo, consultorio, UUID.randomUUID());
    }

    // El conteo de intentos fallidos debe conservarse aunque se lance la excepción de credenciales.
    @Override
    @Transactional(noRollbackFor = NoAutenticadoException.class)
    public ResultadoSesion iniciarSesion(LoginRequest solicitud) {
        Instant ahora = reloj.instant();
        Usuario usuario = usuarios.buscarPorEmail(solicitud.email()).orElse(null);
        if (usuario == null) {
            codificador.matches(solicitud.password(), hashFicticio);
            registrarLogin(ResultadoBitacora.FALLIDO, null, null);
            throw new NoAutenticadoException(MENSAJE_CREDENCIALES);
        }
        Nutriologo nutriologo = usuario.getRol() == RolUsuario.NUTRIOLOGO
                ? nutriologos.obtenerPorUsuarioId(usuario.getId())
                : null;
        Long consultorioId = nutriologo == null ? null : nutriologo.getConsultorioId();

        // Una cuenta bloqueada no prueba la contraseña: así no se puede adivinar durante el bloqueo.
        if (usuario.estaBloqueado(ahora) || !usuario.isActivo() || nutriologo == null) {
            registrarLogin(ResultadoBitacora.FALLIDO, usuario.getId(), consultorioId);
            throw new NoAutenticadoException(MENSAJE_CREDENCIALES);
        }
        if (!codificador.matches(solicitud.password(), usuario.getPasswordHash())) {
            usuario.registrarIntentoFallido(ahora, maximoIntentosFallidos, duracionBloqueo);
            registrarLogin(ResultadoBitacora.FALLIDO, usuario.getId(), consultorioId);
            throw new NoAutenticadoException(MENSAJE_CREDENCIALES);
        }
        usuario.registrarAcceso(ahora);
        registrarLogin(ResultadoBitacora.EXITO, usuario.getId(), consultorioId);
        return abrirSesion(usuario, nutriologo, consultorios.obtener(consultorioId), UUID.randomUUID());
    }

    // Si se detecta la reutilización de un token, la revocación de la familia debe confirmarse.
    @Override
    @Transactional(noRollbackFor = NoAutenticadoException.class)
    public ResultadoSesion renovar(String tokenRenovacion) {
        Instant ahora = reloj.instant();
        RefreshToken token = tokensDeRenovacion
                .buscarParaActualizar(TokenRenovacion.hash(tokenRenovacion))
                .orElseThrow(() -> new NoAutenticadoException(MENSAJE_SESION_EXPIRADA));

        if (token.fueUsado()) {
            tokensDeRenovacion.revocarFamilia(token.getFamilia(), ahora);
            throw new NoAutenticadoException(MENSAJE_SESION_EXPIRADA);
        }
        if (token.estaRevocadoOExpirado(ahora)) {
            throw new NoAutenticadoException(MENSAJE_SESION_EXPIRADA);
        }
        Usuario usuario = usuarios.obtener(token.getUsuarioId());
        if (!usuario.isActivo() || usuario.getRol() != RolUsuario.NUTRIOLOGO) {
            throw new NoAutenticadoException(MENSAJE_SESION_EXPIRADA);
        }
        token.marcarUsado(ahora);
        Nutriologo nutriologo = nutriologos.obtenerPorUsuarioId(usuario.getId());
        return abrirSesion(usuario, nutriologo, consultorios.obtener(nutriologo.getConsultorioId()), token.getFamilia());
    }

    @Override
    @Transactional
    public void cerrarSesion(String tokenRenovacion) {
        if (tokenRenovacion == null || tokenRenovacion.isBlank()) {
            return;
        }
        tokensDeRenovacion
                .buscarParaActualizar(TokenRenovacion.hash(tokenRenovacion))
                .ifPresent(token -> tokensDeRenovacion.revocarFamilia(token.getFamilia(), reloj.instant()));
    }

    @Override
    @Transactional(readOnly = true)
    public UsuarioResponse obtenerUsuarioActual() {
        Long usuarioId = TenantContext.usuarioIdActual();
        Nutriologo nutriologo = nutriologos.obtenerPorUsuarioId(usuarioId);
        return mapper.aResponse(
                nutriologo.getUsuario(), nutriologo, consultorios.obtener(TenantContext.consultorioIdActual()));
    }

    private ResultadoSesion abrirSesion(Usuario usuario, Nutriologo nutriologo, Consultorio consultorio, UUID familia) {
        UsuarioAutenticado autenticado = mapper.aUsuarioAutenticado(usuario, nutriologo);
        String tokenRenovacion = TokenRenovacion.generar();
        tokensDeRenovacion.save(new RefreshToken(
                usuario.getId(),
                familia,
                TokenRenovacion.hash(tokenRenovacion),
                reloj.instant().plus(vigenciaRenovacion)));
        SesionResponse sesion = new SesionResponse(
                jwtService.generar(autenticado),
                TIPO_TOKEN,
                jwtService.segundosDeVigencia(),
                mapper.aResponse(usuario, nutriologo, consultorio));
        return new ResultadoSesion(sesion, tokenRenovacion);
    }

    private void registrarLogin(ResultadoBitacora resultado, Long usuarioId, Long consultorioId) {
        bitacora.registrar(AccionBitacora.LOGIN, resultado, usuarioId, consultorioId, RECURSO_USUARIO, usuarioId);
    }
}
