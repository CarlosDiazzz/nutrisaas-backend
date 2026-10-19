package mx.nutrisaas.invitaciones.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Locale;
import mx.nutrisaas.consultorio.domain.Consultorio;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.invitaciones.domain.Invitacion;
import mx.nutrisaas.invitaciones.dto.EstadoCuentaMovil;
import mx.nutrisaas.invitaciones.dto.InvitacionRequest;
import mx.nutrisaas.invitaciones.dto.InvitacionResponse;
import mx.nutrisaas.invitaciones.repository.InvitacionRepository;
import mx.nutrisaas.invitaciones.service.CodigoInvitacion;
import mx.nutrisaas.invitaciones.service.InvitacionService;
import mx.nutrisaas.invitaciones.service.PlantillaInvitacion;
import mx.nutrisaas.nutriologo.domain.Nutriologo;
import mx.nutrisaas.nutriologo.service.NutriologoService;
import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.paciente.service.PacienteService;
import mx.nutrisaas.shared.bitacora.AccionBitacora;
import mx.nutrisaas.shared.bitacora.BitacoraService;
import mx.nutrisaas.shared.bitacora.ResultadoBitacora;
import mx.nutrisaas.shared.correo.CorreoNoEnviadoException;
import mx.nutrisaas.shared.correo.EnviadorCorreo;
import mx.nutrisaas.shared.exception.ConflictoException;
import mx.nutrisaas.shared.exception.ReglaDeNegocioException;
import mx.nutrisaas.shared.exception.ServicioExternoNoDisponibleException;
import mx.nutrisaas.shared.tenant.TenantContext;
import mx.nutrisaas.usuario.service.UsuarioService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvitacionServiceImpl implements InvitacionService {

    private static final Logger log = LoggerFactory.getLogger(InvitacionServiceImpl.class);
    static final String MENSAJE_CORREO_EN_USO = "Este correo ya tiene una cuenta en NutriSaaS.";
    static final String MENSAJE_PACIENTE_DE_BAJA = "El paciente está dado de baja.";
    static final String MENSAJE_CORREO_DE_LA_CUENTA =
            "Para restablecer el acceso usa el correo con el que el paciente activó su cuenta.";
    static final String MENSAJE_CORREO_NO_ENVIADO = "No pudimos enviar el correo de invitación. Intenta de nuevo.";
    private static final String RECURSO = "PACIENTE";

    private final InvitacionRepository invitaciones;
    private final PacienteService pacientes;
    private final UsuarioService usuarios;
    private final NutriologoService nutriologos;
    private final ConsultorioService consultorios;
    private final PlantillaInvitacion plantilla;
    private final EnviadorCorreo enviador;
    private final BitacoraService bitacora;
    private final Clock reloj;
    private final Duration vigencia;

    public InvitacionServiceImpl(
            InvitacionRepository invitaciones,
            PacienteService pacientes,
            UsuarioService usuarios,
            NutriologoService nutriologos,
            ConsultorioService consultorios,
            PlantillaInvitacion plantilla,
            EnviadorCorreo enviador,
            BitacoraService bitacora,
            Clock reloj,
            @Value("${nutrisaas.invitaciones.vigencia-dias}") long diasDeVigencia) {
        this.invitaciones = invitaciones;
        this.pacientes = pacientes;
        this.usuarios = usuarios;
        this.nutriologos = nutriologos;
        this.consultorios = consultorios;
        this.plantilla = plantilla;
        this.enviador = enviador;
        this.bitacora = bitacora;
        this.reloj = reloj;
        this.vigencia = Duration.ofDays(diasDeVigencia);
    }

    @Override
    @Transactional(readOnly = true)
    public InvitacionResponse obtenerEstado(Long pacienteId) {
        Paciente paciente = pacientes.obtenerDelConsultorio(pacienteId);
        Invitacion pendiente = invitaciones.buscarSinResolver(pacienteId).orElse(null);
        return estado(paciente, pendiente);
    }

    // El correo se envía dentro de la transacción: si falla, se revierte y la invitación anterior sigue vigente.
    @Override
    @Transactional
    public InvitacionResponse invitar(Long pacienteId, InvitacionRequest solicitud) {
        Paciente paciente = pacientes.obtenerDelConsultorio(pacienteId);
        if (!paciente.estaActivo()) {
            throw new ReglaDeNegocioException(MENSAJE_PACIENTE_DE_BAJA);
        }
        String email = solicitud.email().trim().toLowerCase(Locale.ROOT);
        validarCorreo(paciente, email);

        Instant ahora = reloj.instant();
        invitaciones.buscarSinResolverParaActualizar(pacienteId).ifPresent(anterior -> anterior.revocar(ahora));
        // La revocación debe llegar a la base antes del INSERT: el índice único permite una sola pendiente.
        invitaciones.flush();

        String codigo = CodigoInvitacion.generar();
        Invitacion nueva = invitaciones.save(new Invitacion(
                paciente.getConsultorioId(), pacienteId, email, CodigoInvitacion.hash(codigo), ahora.plus(vigencia)));
        enviarCorreo(paciente, nueva, codigo);
        registrar(AccionBitacora.INVITAR_PACIENTE, pacienteId);
        return estado(paciente, nueva);
    }

    @Override
    @Transactional
    public void revocar(Long pacienteId) {
        pacientes.obtenerDelConsultorio(pacienteId);
        invitaciones.buscarSinResolverParaActualizar(pacienteId).ifPresent(pendiente -> {
            pendiente.revocar(reloj.instant());
            registrar(AccionBitacora.REVOCAR_INVITACION, pacienteId);
        });
    }

    private void validarCorreo(Paciente paciente, String email) {
        if (paciente.getUsuarioId() != null) {
            // Restablecer el acceso: la invitación solo puede ir al correo de la cuenta que ya existe.
            if (!usuarios.obtener(paciente.getUsuarioId()).getEmail().equals(email)) {
                throw new ReglaDeNegocioException(MENSAJE_CORREO_DE_LA_CUENTA);
            }
            return;
        }
        if (usuarios.buscarPorEmail(email).isPresent()) {
            throw new ConflictoException(MENSAJE_CORREO_EN_USO);
        }
    }

    private void enviarCorreo(Paciente paciente, Invitacion invitacion, String codigo) {
        Nutriologo nutriologo = nutriologos.obtenerPorUsuarioId(TenantContext.usuarioIdActual());
        Consultorio consultorio = consultorios.obtener(paciente.getConsultorioId());
        var datos = new PlantillaInvitacion.Datos(
                invitacion.getEmail(),
                paciente.getNombre(),
                nutriologo.getNombre() + " " + nutriologo.getPrimerApellido(),
                consultorio.getNombre(),
                ZoneId.of(consultorio.getZonaHoraria()),
                codigo,
                invitacion.getExpiraEn());
        try {
            enviador.enviar(plantilla.armar(datos));
        } catch (CorreoNoEnviadoException ex) {
            log.warn("No se pudo enviar la invitación {} del paciente {}", invitacion.getId(), paciente.getId(), ex);
            throw new ServicioExternoNoDisponibleException(MENSAJE_CORREO_NO_ENVIADO);
        }
    }

    private InvitacionResponse estado(Paciente paciente, Invitacion sinResolver) {
        String sugerido = paciente.getEmailContacto();
        if (paciente.getUsuarioId() != null) {
            String correoDeLaCuenta = usuarios.obtener(paciente.getUsuarioId()).getEmail();
            return new InvitacionResponse(EstadoCuentaMovil.ACTIVA, correoDeLaCuenta, null, sugerido);
        }
        if (sinResolver == null) {
            return new InvitacionResponse(EstadoCuentaMovil.SIN_CUENTA, null, null, sugerido);
        }
        EstadoCuentaMovil estado =
                sinResolver.estaVigente(reloj.instant()) ? EstadoCuentaMovil.PENDIENTE : EstadoCuentaMovil.VENCIDA;
        return new InvitacionResponse(estado, sinResolver.getEmail(), sinResolver.getExpiraEn(), sugerido);
    }

    private void registrar(AccionBitacora accion, Long pacienteId) {
        bitacora.registrarAlConfirmar(
                accion, ResultadoBitacora.EXITO, TenantContext.usuarioIdActual(), TenantContext.consultorioIdActual(), RECURSO, pacienteId);
    }
}
