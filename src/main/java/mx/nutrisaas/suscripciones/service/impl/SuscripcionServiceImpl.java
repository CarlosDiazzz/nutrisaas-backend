package mx.nutrisaas.suscripciones.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import mx.nutrisaas.consultorio.domain.Consultorio;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.nutriologo.domain.Nutriologo;
import mx.nutrisaas.nutriologo.service.NutriologoService;
import mx.nutrisaas.paciente.service.PacienteService;
import mx.nutrisaas.shared.bitacora.AccionBitacora;
import mx.nutrisaas.shared.bitacora.BitacoraService;
import mx.nutrisaas.shared.bitacora.ResultadoBitacora;
import mx.nutrisaas.shared.correo.EnviadorCorreo;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.tenant.TenantContext;
import mx.nutrisaas.suscripciones.domain.EstadoSuscripcion;
import mx.nutrisaas.suscripciones.domain.PlanSuscripcion;
import mx.nutrisaas.suscripciones.domain.Suscripcion;
import mx.nutrisaas.suscripciones.dto.PlanSuscripcionResponse;
import mx.nutrisaas.suscripciones.dto.SolicitudCambioPlanRequest;
import mx.nutrisaas.suscripciones.dto.SuscripcionResponse;
import mx.nutrisaas.suscripciones.repository.PlanSuscripcionRepository;
import mx.nutrisaas.suscripciones.repository.SuscripcionRepository;
import mx.nutrisaas.suscripciones.service.PlantillaSuscripcion;
import mx.nutrisaas.suscripciones.service.SituacionSuscripcionService;
import mx.nutrisaas.suscripciones.service.SuscripcionService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SuscripcionServiceImpl implements SuscripcionService {

    private static final String RECURSO_PLAN = "PLAN_SUSCRIPCION";

    private final SuscripcionRepository suscripciones;
    private final PlanSuscripcionRepository planes;
    private final SituacionSuscripcionService situaciones;
    private final ConsultorioService consultorios;
    private final PacienteService pacientes;
    private final NutriologoService nutriologos;
    private final EnviadorCorreo enviador;
    private final PlantillaSuscripcion plantilla;
    private final BitacoraService bitacora;
    private final Clock reloj;
    private final int diasDePrueba;
    private final String correoDePagos;
    private final String instruccionesDePago;

    public SuscripcionServiceImpl(
            SuscripcionRepository suscripciones,
            PlanSuscripcionRepository planes,
            SituacionSuscripcionService situaciones,
            ConsultorioService consultorios,
            PacienteService pacientes,
            NutriologoService nutriologos,
            EnviadorCorreo enviador,
            PlantillaSuscripcion plantilla,
            BitacoraService bitacora,
            Clock reloj,
            @Value("${nutrisaas.suscripcion.dias-de-prueba}") int diasDePrueba,
            @Value("${nutrisaas.admin.correo-pagos}") String correoDePagos,
            @Value("${nutrisaas.admin.instrucciones-pago}") String instruccionesDePago) {
        this.suscripciones = suscripciones;
        this.planes = planes;
        this.situaciones = situaciones;
        this.consultorios = consultorios;
        this.pacientes = pacientes;
        this.nutriologos = nutriologos;
        this.enviador = enviador;
        this.plantilla = plantilla;
        this.bitacora = bitacora;
        this.reloj = reloj;
        this.diasDePrueba = diasDePrueba;
        this.correoDePagos = correoDePagos;
        this.instruccionesDePago = instruccionesDePago;
    }

    @Override
    @Transactional
    public void iniciarPrueba(Consultorio consultorio) {
        PlanSuscripcion plan = planes
                .findByNombre(PlanSuscripcion.NOMBRE_PRUEBA)
                .orElseThrow(() -> new IllegalStateException("Falta el plan " + PlanSuscripcion.NOMBRE_PRUEBA + " del catálogo."));
        LocalDate hoy = LocalDate.now(reloj.withZone(ZoneId.of(consultorio.getZonaHoraria())));
        suscripciones.save(Suscripcion.prueba(consultorio.getId(), plan, hoy, diasDePrueba));
        situaciones.invalidar(consultorio.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public SuscripcionResponse obtenerActual() {
        EstadoSuscripcion estado = situaciones.obtener(TenantContext.consultorioIdActual());
        int nutriologosActivos = nutriologos.listarDelConsultorio().size();
        return new SuscripcionResponse(
                estado.situacion(),
                estado.situacion().esSoloLectura(),
                estado.vence(),
                estado.diasRestantes(),
                estado.tienePlan()
                        ? new SuscripcionResponse.Plan(
                                estado.planId(),
                                estado.planNombre(),
                                estado.precioMensual(),
                                estado.maxPacientes(),
                                estado.maxNutriologos())
                        : null,
                estado.inicio() == null ? null : new SuscripcionResponse.Periodo(estado.inicio(), estado.venceElPeriodo(), estado.esPrueba()),
                new SuscripcionResponse.Uso(pacientes.contarActivos(), estado.maxPacientes()),
                new SuscripcionResponse.Uso(nutriologosActivos, estado.maxNutriologos()),
                estado.vence() == null || !estado.tienePlan()
                        ? null
                        : new SuscripcionResponse.SiguientePago(estado.vence().plusDays(1), estado.precioMensual()),
                instruccionesDePago);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanSuscripcionResponse> listarPlanes() {
        Short actual = situaciones.obtener(TenantContext.consultorioIdActual()).planId();
        return planes.findByActivoTrueOrderByPrecioMensualAsc().stream()
                .map(p -> new PlanSuscripcionResponse(
                        p.getId(), p.getNombre(), p.getPrecioMensual(), p.getMaxPacientes(), p.getMaxNutriologos(), p.getId().equals(actual)))
                .toList();
    }

    @Override
    @Transactional
    public void solicitarCambioDePlan(SolicitudCambioPlanRequest solicitud) {
        Long consultorioId = TenantContext.consultorioIdActual();
        PlanSuscripcion solicitado = planes
                .findById(solicitud.planId())
                .filter(PlanSuscripcion::estaActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Plan no encontrado."));
        EstadoSuscripcion estado = situaciones.obtener(consultorioId);
        Nutriologo responsable = nutriologos.obtenerResponsable(consultorioId);

        enviador.enviar(plantilla.solicitudDeCambio(new PlantillaSuscripcion.DatosSolicitud(
                correoDePagos,
                consultorios.obtener(consultorioId).getNombre(),
                responsable.nombreCompleto(),
                responsable.getUsuario().getEmail(),
                estado.planNombre() == null ? "Sin plan" : estado.planNombre(),
                solicitado.getNombre(),
                solicitud.comentario())));
        bitacora.registrarConDetalle(
                AccionBitacora.SOLICITUD_CAMBIO_PLAN,
                ResultadoBitacora.EXITO,
                TenantContext.usuarioIdActual(),
                consultorioId,
                RECURSO_PLAN,
                solicitado.getId().longValue(),
                "Solicita el plan %s (actual: %s)".formatted(solicitado.getNombre(), estado.planNombre() == null ? "ninguno" : estado.planNombre()));
    }
}
