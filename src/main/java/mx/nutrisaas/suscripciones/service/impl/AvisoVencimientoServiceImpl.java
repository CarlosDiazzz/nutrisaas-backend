package mx.nutrisaas.suscripciones.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import mx.nutrisaas.consultorio.domain.Consultorio;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.nutriologo.domain.Nutriologo;
import mx.nutrisaas.nutriologo.service.NutriologoService;
import mx.nutrisaas.shared.bitacora.AccionBitacora;
import mx.nutrisaas.shared.bitacora.BitacoraService;
import mx.nutrisaas.shared.bitacora.ResultadoBitacora;
import mx.nutrisaas.shared.correo.CorreoNoEnviadoException;
import mx.nutrisaas.shared.correo.EnviadorCorreo;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.suscripciones.domain.EstadoSuscripcion;
import mx.nutrisaas.suscripciones.domain.SituacionSuscripcion;
import mx.nutrisaas.suscripciones.service.AvisoVencimientoService;
import mx.nutrisaas.suscripciones.service.PlantillaSuscripcion;
import mx.nutrisaas.suscripciones.service.SituacionSuscripcionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AvisoVencimientoServiceImpl implements AvisoVencimientoService {

    private static final Logger log = LoggerFactory.getLogger(AvisoVencimientoServiceImpl.class);
    private static final String RUTA_SUSCRIPCION = "/nutriologo/consultorio?tab=suscripcion";
    private static final String PREFIJO_RECURSO = "AVISO_";

    private final ConsultorioService consultorios;
    private final SituacionSuscripcionService situaciones;
    private final NutriologoService nutriologos;
    private final EnviadorCorreo enviador;
    private final PlantillaSuscripcion plantilla;
    private final BitacoraService bitacora;
    private final Clock reloj;
    private final int horaDelAviso;
    private final List<Integer> diasDeAnticipacion;
    private final String urlWeb;
    private final String instruccionesDePago;

    public AvisoVencimientoServiceImpl(
            ConsultorioService consultorios,
            SituacionSuscripcionService situaciones,
            NutriologoService nutriologos,
            EnviadorCorreo enviador,
            PlantillaSuscripcion plantilla,
            BitacoraService bitacora,
            Clock reloj,
            @Value("${nutrisaas.suscripcion.avisos.hora}") int horaDelAviso,
            @Value("${nutrisaas.suscripcion.avisos.dias-de-anticipacion}") List<Integer> diasDeAnticipacion,
            @Value("${nutrisaas.suscripcion.url-web}") String urlWeb,
            @Value("${nutrisaas.admin.instrucciones-pago}") String instruccionesDePago) {
        this.consultorios = consultorios;
        this.situaciones = situaciones;
        this.nutriologos = nutriologos;
        this.enviador = enviador;
        this.plantilla = plantilla;
        this.bitacora = bitacora;
        this.reloj = reloj;
        this.horaDelAviso = horaDelAviso;
        this.diasDeAnticipacion = diasDeAnticipacion;
        this.urlWeb = urlWeb;
        this.instruccionesDePago = instruccionesDePago;
    }

    @Override
    @Transactional(readOnly = true)
    public int enviarPendientes() {
        int enviados = 0;
        for (Consultorio consultorio : consultorios.listarTodos()) {
            ZoneId zona = ZoneId.of(consultorio.getZonaHoraria());
            ZonedDateTime ahora = ZonedDateTime.now(reloj.withZone(zona));
            if (ahora.getHour() == horaDelAviso && avisar(consultorio, ahora.toLocalDate())) {
                enviados++;
            }
        }
        return enviados;
    }

    private boolean avisar(Consultorio consultorio, LocalDate hoy) {
        EstadoSuscripcion estado = situaciones.obtener(consultorio.getId());
        if (estado.situacion() == SituacionSuscripcion.SUSPENDIDO || estado.situacion() == SituacionSuscripcion.VENCIDA) {
            return false;
        }
        int diasParaVencer = (int) ChronoUnit.DAYS.between(hoy, estado.vence());
        if (!diasDeAnticipacion.contains(diasParaVencer)) {
            return false;
        }
        Nutriologo responsable;
        try {
            responsable = nutriologos.obtenerResponsable(consultorio.getId());
        } catch (RecursoNoEncontradoException ex) {
            return false;
        }
        String recurso = PREFIJO_RECURSO + hoy;
        Long usuarioId = responsable.getUsuarioId();
        if (bitacora.existe(AccionBitacora.AVISO_VENCIMIENTO, usuarioId, recurso)) {
            return false;
        }
        try {
            enviador.enviar(plantilla.avisoDeVencimiento(new PlantillaSuscripcion.DatosAviso(
                    responsable.getUsuario().getEmail(),
                    responsable.getNombre(),
                    consultorio.getNombre(),
                    estado.planNombre(),
                    estado.esPrueba(),
                    estado.vence(),
                    diasParaVencer,
                    instruccionesDePago,
                    urlWeb + RUTA_SUSCRIPCION)));
        } catch (CorreoNoEnviadoException ex) {
            // Se reintenta en la siguiente ejecución del día: todavía no quedó registrado como enviado.
            log.warn("No se pudo enviar el aviso de vencimiento del consultorio {}", consultorio.getId(), ex);
            return false;
        }
        bitacora.registrar(
                AccionBitacora.AVISO_VENCIMIENTO,
                ResultadoBitacora.EXITO,
                usuarioId,
                consultorio.getId(),
                recurso,
                consultorio.getId());
        return true;
    }
}
