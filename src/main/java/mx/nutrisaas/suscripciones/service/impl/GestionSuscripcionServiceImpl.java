package mx.nutrisaas.suscripciones.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import mx.nutrisaas.consultorio.domain.Consultorio;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.shared.exception.ConflictoException;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.exception.SolicitudInvalidaException;
import mx.nutrisaas.suscripciones.domain.LimitePacientesException;
import mx.nutrisaas.suscripciones.domain.PagoSuscripcion;
import mx.nutrisaas.suscripciones.domain.PlanSuscripcion;
import mx.nutrisaas.suscripciones.domain.Suscripcion;
import mx.nutrisaas.suscripciones.repository.PagoSuscripcionRepository;
import mx.nutrisaas.suscripciones.repository.PlanSuscripcionRepository;
import mx.nutrisaas.suscripciones.repository.SuscripcionRepository;
import mx.nutrisaas.suscripciones.service.GestionSuscripcionService;
import mx.nutrisaas.suscripciones.service.SituacionSuscripcionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GestionSuscripcionServiceImpl implements GestionSuscripcionService {

    private final SuscripcionRepository suscripciones;
    private final PagoSuscripcionRepository pagos;
    private final PlanSuscripcionRepository planes;
    private final SituacionSuscripcionService situaciones;
    private final ConsultorioService consultorios;
    private final Clock reloj;

    public GestionSuscripcionServiceImpl(
            SuscripcionRepository suscripciones,
            PagoSuscripcionRepository pagos,
            PlanSuscripcionRepository planes,
            SituacionSuscripcionService situaciones,
            ConsultorioService consultorios,
            Clock reloj) {
        this.suscripciones = suscripciones;
        this.pagos = pagos;
        this.planes = planes;
        this.situaciones = situaciones;
        this.consultorios = consultorios;
        this.reloj = reloj;
    }

    private LocalDate hoyEn(Consultorio consultorio) {
        return LocalDate.now(reloj.withZone(ZoneId.of(consultorio.getZonaHoraria())));
    }

    private PlanSuscripcion planActivo(Short planId) {
        return planes.findById(planId)
                .filter(PlanSuscripcion::estaActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Plan no encontrado."));
    }

    @Override
    @Transactional
    public PeriodoConPago registrarPago(Long consultorioId, RegistroPago datos, Long administradorId) {
        // El bloqueo del consultorio serializa dos pagos simultáneos: sin él, ambos calcularían el mismo inicio.
        Consultorio consultorio = consultorios.bloquear(consultorioId);
        LocalDate hoy = hoyEn(consultorio);
        if (datos.pagadoEl().isAfter(hoy)) {
            throw new SolicitudInvalidaException("La fecha de pago no puede ser futura.");
        }
        PlanSuscripcion plan = planActivo(datos.planId());
        LocalDate ultimoFin = suscripciones.findByConsultorioIdAndCanceladaEnIsNullOrderByFechaInicioAsc(consultorioId).stream()
                .map(Suscripcion::getFechaFin)
                .max(Comparator.naturalOrder())
                .orElse(hoy);
        LocalDate inicio = ultimoFin.isAfter(hoy) ? ultimoFin : hoy;

        Suscripcion periodo = suscripciones.saveAndFlush(Suscripcion.pagada(
                consultorioId, plan, plan.getPrecioMensual(), inicio, inicio.plusMonths(datos.meses())));
        PagoSuscripcion pago = pagos.save(new PagoSuscripcion(
                consultorioId,
                periodo.getId(),
                datos.monto(),
                datos.metodo(),
                vacioANulo(datos.referencia()),
                datos.pagadoEl(),
                administradorId,
                vacioANulo(datos.notas())));
        situaciones.invalidar(consultorioId);
        return new PeriodoConPago(periodo, pago);
    }

    @Override
    @Transactional
    public Suscripcion cambiarPlan(Long consultorioId, Short planId, long pacientesActivos) {
        Consultorio consultorio = consultorios.bloquear(consultorioId);
        LocalDate hoy = hoyEn(consultorio);
        PlanSuscripcion nuevo = planActivo(planId);
        Suscripcion vigente = suscripciones.findByConsultorioIdAndCanceladaEnIsNullOrderByFechaInicioAsc(consultorioId).stream()
                .filter(p -> p.rigeEl(hoy))
                .findFirst()
                .orElseThrow(() -> new ConflictoException(
                        "El consultorio no tiene un periodo vigente: registra un pago para activarlo."));
        if (vigente.getPlan().getId().equals(nuevo.getId())) {
            throw new ConflictoException("El consultorio ya tiene el plan " + nuevo.getNombre() + ".");
        }
        if (nuevo.getMaxPacientes() != null && pacientesActivos > nuevo.getMaxPacientes()) {
            throw new LimitePacientesException(nuevo.getMaxPacientes(), nuevo.getNombre());
        }
        vigente.cancelar(reloj.instant());
        // Se escribe la cancelación antes del periodo nuevo: Hibernate ejecutaría el INSERT primero y el EXCLUDE de traslapes lo rechazaría.
        suscripciones.saveAndFlush(vigente);
        Suscripcion periodoNuevo = suscripciones.saveAndFlush(
                vigente.esPrueba()
                        ? Suscripcion.prueba(consultorioId, nuevo, hoy, (int) java.time.temporal.ChronoUnit.DAYS.between(hoy, vigente.getFechaFin()))
                        : Suscripcion.pagada(consultorioId, nuevo, nuevo.getPrecioMensual(), hoy, vigente.getFechaFin()));
        situaciones.invalidar(consultorioId);
        return periodoNuevo;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PeriodoConPago> historial(Long consultorioId) {
        List<Suscripcion> periodos = suscripciones.findByConsultorioIdOrderByFechaInicioDesc(consultorioId);
        Map<Long, PagoSuscripcion> pagoDe = periodos.isEmpty()
                ? Map.of()
                : pagos.findBySuscripcionIdIn(periodos.stream().map(Suscripcion::getId).toList()).stream()
                        .collect(Collectors.toMap(PagoSuscripcion::getSuscripcionId, Function.identity()));
        return periodos.stream().map(p -> new PeriodoConPago(p, pagoDe.get(p.getId()))).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, List<Suscripcion>> periodosDe(Collection<Long> consultorioIds) {
        if (consultorioIds.isEmpty()) {
            return Map.of();
        }
        return suscripciones.findByConsultorioIdInAndCanceladaEnIsNull(consultorioIds).stream()
                .collect(Collectors.groupingBy(Suscripcion::getConsultorioId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanSuscripcion> listarPlanes() {
        return planes.findAllByOrderByPrecioMensualAscNombreAsc();
    }

    @Override
    @Transactional
    public PlanSuscripcion crearPlan(String nombre, BigDecimal precioMensual, Integer maxPacientes, Integer maxNutriologos) {
        String limpio = nombre.trim();
        if (planes.findByNombre(limpio).isPresent()) {
            throw new ConflictoException("Ya existe un plan con ese nombre.");
        }
        return planes.saveAndFlush(new PlanSuscripcion(limpio, precioMensual, maxPacientes, maxNutriologos));
    }

    @Override
    @Transactional
    public PlanSuscripcion editarPlan(
            Short id, String nombre, BigDecimal precioMensual, Integer maxPacientes, Integer maxNutriologos, boolean activo) {
        PlanSuscripcion plan = planes.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Plan no encontrado."));
        String limpio = nombre.trim();
        planes.findByNombre(limpio).filter(otro -> !otro.getId().equals(id)).ifPresent(otro -> {
            throw new ConflictoException("Ya existe un plan con ese nombre.");
        });
        if (plan.getNombre().equals(PlanSuscripcion.NOMBRE_PRUEBA) && !limpio.equals(plan.getNombre())) {
            throw new ConflictoException("El plan de la prueba gratuita (" + PlanSuscripcion.NOMBRE_PRUEBA + ") no se puede renombrar.");
        }
        if (!activo && plan.estaActivo() && planes.countByActivoTrue() <= 1) {
            throw new ConflictoException("No se puede desactivar el último plan activo.");
        }
        plan.actualizar(limpio, precioMensual, maxPacientes, maxNutriologos, activo);
        return planes.saveAndFlush(plan);
    }

    private static String vacioANulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
