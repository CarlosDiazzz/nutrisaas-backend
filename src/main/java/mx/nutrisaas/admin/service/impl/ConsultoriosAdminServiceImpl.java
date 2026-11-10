package mx.nutrisaas.admin.service.impl;

import java.text.Normalizer;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import mx.nutrisaas.admin.dto.CambioPlanRequest;
import mx.nutrisaas.admin.dto.ConsultorioAdminDetalle;
import mx.nutrisaas.admin.dto.ConsultorioAdminResumen;
import mx.nutrisaas.admin.dto.PeriodoAdminResponse;
import mx.nutrisaas.admin.dto.RegistrarPagoRequest;
import mx.nutrisaas.admin.dto.SuspenderRequest;
import mx.nutrisaas.admin.repository.BitacoraAdminRepository;
import mx.nutrisaas.admin.repository.EstadisticasAdminRepository;
import mx.nutrisaas.admin.repository.EstadisticasAdminRepository.FilaConsultorio;
import mx.nutrisaas.admin.repository.EstadisticasAdminRepository.UsoConsultorio;
import mx.nutrisaas.admin.service.ConsultoriosAdminService;
import mx.nutrisaas.admin.service.SituacionesAdmin;
import mx.nutrisaas.admin.service.SituacionesAdmin.Fila;
import mx.nutrisaas.auth.service.SesionService;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.nutriologo.service.NutriologoService;
import mx.nutrisaas.shared.bitacora.AccionBitacora;
import mx.nutrisaas.shared.bitacora.BitacoraService;
import mx.nutrisaas.shared.bitacora.ResultadoBitacora;
import mx.nutrisaas.shared.dto.PaginaResponse;
import mx.nutrisaas.shared.exception.ConflictoException;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.tenant.TenantContext;
import mx.nutrisaas.suscripciones.domain.EstadoSuscripcion;
import mx.nutrisaas.suscripciones.domain.SituacionSuscripcion;
import mx.nutrisaas.suscripciones.domain.Suscripcion;
import mx.nutrisaas.suscripciones.service.GestionSuscripcionService;
import mx.nutrisaas.suscripciones.service.GestionSuscripcionService.PeriodoConPago;
import mx.nutrisaas.suscripciones.service.GestionSuscripcionService.RegistroPago;
import mx.nutrisaas.suscripciones.service.SituacionSuscripcionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orquesta las operaciones del administrador. No es transaccional: cada operación de fondo ({@code GestionSuscripcionService},
 * {@code ConsultorioService}) tiene su propia transacción, y la bitácora se escribe después de que se confirma.
 */
@Service
public class ConsultoriosAdminServiceImpl implements ConsultoriosAdminService {

    private static final String RECURSO_SUSCRIPCION = "SUSCRIPCION";
    private static final String RECURSO_CONSULTORIO = "CONSULTORIO";
    private static final int DIAS_DE_LA_SEMANA = 7;
    /** Lo que el panel muestra en «Requieren atención»: por vencer, vencidos y suspendidos. */
    static final Set<SituacionSuscripcion> REQUIEREN_ATENCION = EnumSet.of(
            SituacionSuscripcion.POR_VENCER,
            SituacionSuscripcion.PRUEBA_POR_VENCER,
            SituacionSuscripcion.VENCIDA,
            SituacionSuscripcion.SUSPENDIDO);

    private final SituacionesAdmin situaciones;
    private final GestionSuscripcionService suscripciones;
    private final SituacionSuscripcionService cacheDeSituacion;
    private final ConsultorioService consultorios;
    private final NutriologoService nutriologos;
    private final SesionService sesiones;
    private final BitacoraService bitacora;
    private final EstadisticasAdminRepository estadisticas;
    private final BitacoraAdminRepository bitacoraAdmin;
    private final Clock reloj;

    public ConsultoriosAdminServiceImpl(
            SituacionesAdmin situaciones,
            GestionSuscripcionService suscripciones,
            SituacionSuscripcionService cacheDeSituacion,
            ConsultorioService consultorios,
            NutriologoService nutriologos,
            SesionService sesiones,
            BitacoraService bitacora,
            EstadisticasAdminRepository estadisticas,
            BitacoraAdminRepository bitacoraAdmin,
            Clock reloj) {
        this.situaciones = situaciones;
        this.suscripciones = suscripciones;
        this.cacheDeSituacion = cacheDeSituacion;
        this.consultorios = consultorios;
        this.nutriologos = nutriologos;
        this.sesiones = sesiones;
        this.bitacora = bitacora;
        this.estadisticas = estadisticas;
        this.bitacoraAdmin = bitacoraAdmin;
        this.reloj = reloj;
    }

    /** Fila del listado; el «vence» va vacío si el consultorio está suspendido (no tiene servicio). */
    public static ConsultorioAdminResumen aResumen(Fila fila) {
        EstadoSuscripcion estado = fila.estado();
        FilaConsultorio datos = fila.datos();
        boolean suspendido = estado.situacion() == SituacionSuscripcion.SUSPENDIDO;
        return new ConsultorioAdminResumen(
                datos.id(),
                datos.nombre(),
                datos.responsable(),
                estado.planId(),
                estado.planNombre(),
                estado.esPrueba(),
                estado.situacion(),
                datos.nutriologos(),
                datos.pacientesActivos(),
                suspendido ? null : estado.vence());
    }

    @Override
    @Transactional(readOnly = true)
    public PaginaResponse<ConsultorioAdminResumen> listar(
            String texto, SituacionSuscripcion situacion, Short planId, boolean soloAtencion, int pagina, int tamano) {
        String buscado = normalizar(texto);
        Comparator<Fila> orden = soloAtencion
                ? Comparator.comparing((Fila f) -> f.estado().vence(), Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(f -> normalizar(f.datos().nombre()))
                : Comparator.comparing(f -> normalizar(f.datos().nombre()));
        List<ConsultorioAdminResumen> filtrados = situaciones.todos().stream()
                .filter(f -> !soloAtencion || REQUIEREN_ATENCION.contains(f.estado().situacion()))
                .filter(f -> situacion == null || f.estado().situacion() == situacion)
                .filter(f -> planId == null || planId.equals(f.estado().planId()))
                .filter(f -> buscado.isEmpty() || coincide(f.datos(), buscado))
                .sorted(orden)
                .map(ConsultoriosAdminServiceImpl::aResumen)
                .toList();
        return PaginaResponse.deLista(filtrados, pagina, tamano);
    }

    private static boolean coincide(FilaConsultorio datos, String buscado) {
        return normalizar(datos.nombre()).contains(buscado)
                || normalizar(datos.responsable()).contains(buscado)
                || normalizar(datos.responsableCorreo()).contains(buscado);
    }

    /** Minúsculas y sin acentos: «nutricion» encuentra «Nutrición». */
    private static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        return Normalizer.normalize(texto.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    @Override
    @Transactional(readOnly = true)
    public ConsultorioAdminDetalle detalle(Long consultorioId) {
        Fila fila = situaciones.uno(consultorioId).orElseThrow(() -> new RecursoNoEncontradoException("Consultorio no encontrado."));
        EstadoSuscripcion estado = fila.estado();
        FilaConsultorio datos = fila.datos();
        LocalDate hoy = LocalDate.now(reloj.withZone(ZoneOffset.UTC));
        LocalDate lunes = hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        UsoConsultorio uso = estadisticas.usoDe(consultorioId, hoy, lunes, lunes.plusDays(DIAS_DE_LA_SEMANA));
        // Un pago registrado hoy empieza al día siguiente de que termina el actual, o hoy si ya venció.
        LocalDate hoyDelConsultorio = estado.hoy();
        LocalDate nuevoInicio = estado.vence() != null && estado.vence().plusDays(1).isAfter(hoyDelConsultorio)
                ? estado.vence().plusDays(1)
                : hoyDelConsultorio;
        boolean suspendido = estado.situacion() == SituacionSuscripcion.SUSPENDIDO;
        return new ConsultorioAdminDetalle(
                datos.id(),
                datos.nombre(),
                datos.estado(),
                estado.situacion(),
                suspendido ? bitacoraAdmin.ultimoMotivoDeSuspension(consultorioId).orElse(null) : null,
                new ConsultorioAdminDetalle.Suscripcion(
                        estado.tienePlan()
                                ? new ConsultorioAdminDetalle.Plan(
                                        estado.planId(), estado.planNombre(), estado.precioMensual(), estado.maxPacientes(), estado.maxNutriologos())
                                : null,
                        estado.inicio() == null ? null : new ConsultorioAdminDetalle.Periodo(estado.inicio(), estado.venceElPeriodo(), estado.esPrueba()),
                        estado.vence(),
                        estado.diasRestantes(),
                        new ConsultorioAdminDetalle.Limite(datos.pacientesActivos(), estado.maxPacientes()),
                        new ConsultorioAdminDetalle.Limite(datos.nutriologos(), estado.maxNutriologos()),
                        nuevoInicio),
                new ConsultorioAdminDetalle.Consultorio(
                        datos.responsable(), datos.responsableCorreo(), datos.altaEl(), datos.zonaHoraria(), datos.telefono(), datos.direccion()),
                new ConsultorioAdminDetalle.Uso(
                        datos.nutriologos(), datos.pacientesActivos(), datos.pacientesConCuentaMovil(), uso.planesVigentes(), uso.citasEstaSemana()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PeriodoAdminResponse> periodos(Long consultorioId) {
        existe(consultorioId);
        return suscripciones.historial(consultorioId).stream().map(ConsultoriosAdminServiceImpl::aPeriodo).toList();
    }

    static PeriodoAdminResponse aPeriodo(PeriodoConPago conPago) {
        Suscripcion periodo = conPago.periodo();
        var pago = conPago.pago();
        return new PeriodoAdminResponse(
                periodo.getId(),
                periodo.getFechaInicio(),
                periodo.vence(),
                periodo.getPlan().getNombre(),
                periodo.getPrecioMensual(),
                periodo.esPrueba(),
                periodo.getCanceladaEn() != null,
                pago == null
                        ? null
                        : new PeriodoAdminResponse.Pago(
                                pago.getMonto(), pago.getMetodo().name(), pago.getReferencia(), pago.getPagadoEl(), pago.getNotas()));
    }

    private void existe(Long consultorioId) {
        if (situaciones.uno(consultorioId).isEmpty()) {
            throw new RecursoNoEncontradoException("Consultorio no encontrado.");
        }
    }

    @Override
    public PeriodoAdminResponse registrarPago(Long consultorioId, RegistrarPagoRequest solicitud) {
        existe(consultorioId);
        Long administradorId = TenantContext.usuarioIdActual();
        PeriodoConPago creado = suscripciones.registrarPago(
                consultorioId,
                new RegistroPago(
                        solicitud.planId(),
                        solicitud.meses(),
                        solicitud.monto(),
                        solicitud.metodo(),
                        solicitud.referencia(),
                        solicitud.pagadoEl(),
                        solicitud.notas()),
                administradorId);
        Suscripcion periodo = creado.periodo();
        bitacora.registrarConDetalle(
                AccionBitacora.ADMIN_REGISTRAR_PAGO,
                ResultadoBitacora.EXITO,
                administradorId,
                consultorioId,
                RECURSO_SUSCRIPCION,
                periodo.getId(),
                "%s · %d %s · $%s · %s%s".formatted(
                        periodo.getPlan().getNombre(),
                        solicitud.meses(),
                        solicitud.meses() == 1 ? "mes" : "meses",
                        creado.pago().getMonto().toPlainString(),
                        solicitud.metodo(),
                        creado.pago().getReferencia() == null ? "" : " " + creado.pago().getReferencia()));
        return aPeriodo(creado);
    }

    @Override
    public ConsultorioAdminDetalle cambiarPlan(Long consultorioId, CambioPlanRequest solicitud) {
        Fila fila = situaciones.uno(consultorioId).orElseThrow(() -> new RecursoNoEncontradoException("Consultorio no encontrado."));
        String planAnterior = fila.estado().planNombre();
        Long administradorId = TenantContext.usuarioIdActual();
        Suscripcion nuevo = suscripciones.cambiarPlan(consultorioId, solicitud.planId(), fila.datos().pacientesActivos());
        bitacora.registrarConDetalle(
                AccionBitacora.ADMIN_CAMBIAR_PLAN,
                ResultadoBitacora.EXITO,
                administradorId,
                consultorioId,
                RECURSO_SUSCRIPCION,
                nuevo.getId(),
                "%s → %s".formatted(planAnterior, nuevo.getPlan().getNombre()));
        return detalle(consultorioId);
    }

    @Override
    public ConsultorioAdminDetalle suspender(Long consultorioId, SuspenderRequest solicitud) {
        Fila fila = situaciones.uno(consultorioId).orElseThrow(() -> new RecursoNoEncontradoException("Consultorio no encontrado."));
        if (fila.estado().situacion() == SituacionSuscripcion.SUSPENDIDO) {
            throw new ConflictoException("El consultorio ya está suspendido.");
        }
        Long administradorId = TenantContext.usuarioIdActual();
        consultorios.suspender(consultorioId);
        // Además de bloquear el acceso, se cierran las sesiones abiertas de todo su personal: ninguna puede renovarse.
        nutriologos.usuarioIdsDelConsultorio(consultorioId).forEach(sesiones::revocarTodas);
        cacheDeSituacion.invalidar(consultorioId);
        bitacora.registrarConDetalle(
                AccionBitacora.ADMIN_SUSPENDER,
                ResultadoBitacora.EXITO,
                administradorId,
                consultorioId,
                RECURSO_CONSULTORIO,
                consultorioId,
                solicitud.motivo().trim());
        return detalle(consultorioId);
    }

    @Override
    public ConsultorioAdminDetalle reactivar(Long consultorioId) {
        Fila fila = situaciones.uno(consultorioId).orElseThrow(() -> new RecursoNoEncontradoException("Consultorio no encontrado."));
        if (fila.estado().situacion() != SituacionSuscripcion.SUSPENDIDO) {
            throw new ConflictoException("El consultorio no está suspendido.");
        }
        consultorios.reactivar(consultorioId);
        cacheDeSituacion.invalidar(consultorioId);
        bitacora.registrarConDetalle(
                AccionBitacora.ADMIN_REACTIVAR,
                ResultadoBitacora.EXITO,
                TenantContext.usuarioIdActual(),
                consultorioId,
                RECURSO_CONSULTORIO,
                consultorioId,
                null);
        return detalle(consultorioId);
    }
}
