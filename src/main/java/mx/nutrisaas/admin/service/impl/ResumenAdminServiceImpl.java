package mx.nutrisaas.admin.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import mx.nutrisaas.admin.dto.ConsultorioAdminResumen;
import mx.nutrisaas.admin.dto.PuntoMesResponse;
import mx.nutrisaas.admin.dto.ResumenAdminResponse;
import mx.nutrisaas.admin.repository.EstadisticasAdminRepository;
import mx.nutrisaas.admin.repository.EstadisticasAdminRepository.UsoPlataforma;
import mx.nutrisaas.admin.service.ResumenAdminService;
import mx.nutrisaas.admin.service.SituacionesAdmin;
import mx.nutrisaas.admin.service.SituacionesAdmin.Fila;
import mx.nutrisaas.suscripciones.domain.SituacionSuscripcion;
import mx.nutrisaas.suscripciones.domain.Suscripcion;
import mx.nutrisaas.suscripciones.service.GestionSuscripcionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResumenAdminServiceImpl implements ResumenAdminService {

    private static final int FILAS_REQUIEREN_ATENCION = 5;
    private static final int DIAS_DE_LA_SEMANA = 7;
    private static final Set<SituacionSuscripcion> SIN_ESCRITURA = EnumSet.of(SituacionSuscripcion.SUSPENDIDO, SituacionSuscripcion.VENCIDA);
    private static final Set<SituacionSuscripcion> POR_VENCER =
            EnumSet.of(SituacionSuscripcion.POR_VENCER, SituacionSuscripcion.PRUEBA_POR_VENCER);
    private static final Set<SituacionSuscripcion> PAGADOS_AL_CORRIENTE =
            EnumSet.of(SituacionSuscripcion.AL_CORRIENTE, SituacionSuscripcion.POR_VENCER);

    private final SituacionesAdmin situaciones;
    private final EstadisticasAdminRepository estadisticas;
    private final GestionSuscripcionService suscripciones;
    private final Clock reloj;

    public ResumenAdminServiceImpl(
            SituacionesAdmin situaciones,
            EstadisticasAdminRepository estadisticas,
            GestionSuscripcionService suscripciones,
            Clock reloj) {
        this.situaciones = situaciones;
        this.estadisticas = estadisticas;
        this.suscripciones = suscripciones;
        this.reloj = reloj;
    }

    @Override
    @Transactional(readOnly = true)
    public ResumenAdminResponse resumen() {
        List<Fila> filas = situaciones.todos();
        List<Fila> activos = filas.stream().filter(f -> !SIN_ESCRITURA.contains(f.estado().situacion())).toList();
        long enPrueba = activos.stream().filter(f -> f.estado().esPrueba()).count();
        BigDecimal ingreso = filas.stream()
                .filter(f -> PAGADOS_AL_CORRIENTE.contains(f.estado().situacion()))
                .map(f -> f.estado().precioPactado())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<Fila> porVencer = filas.stream().filter(f -> POR_VENCER.contains(f.estado().situacion())).toList();
        List<Fila> requieren = filas.stream()
                .filter(f -> POR_VENCER.contains(f.estado().situacion()) || SIN_ESCRITURA.contains(f.estado().situacion()))
                .sorted(Comparator.comparing((Fila f) -> f.estado().vence(), Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(f -> f.datos().nombre()))
                .toList();

        LocalDate hoy = LocalDate.now(reloj.withZone(ZoneOffset.UTC));
        LocalDate lunes = hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        UsoPlataforma uso = estadisticas.uso(hoy, lunes, lunes.plusDays(DIAS_DE_LA_SEMANA));

        return new ResumenAdminResponse(
                new ResumenAdminResponse.Consultorios(activos.size(), activos.size() - enPrueba, enPrueba),
                ingreso,
                new ResumenAdminResponse.PorVencer(porVencer.size(), porVencer.stream().filter(f -> f.estado().esPrueba()).count()),
                filas.stream().filter(f -> SIN_ESCRITURA.contains(f.estado().situacion())).count(),
                new ResumenAdminResponse.Uso(
                        uso.nutriologos(), uso.pacientesActivos(), uso.pacientesConCuentaMovil(), uso.planesVigentes(), uso.citasEstaSemana()),
                requieren.stream().limit(FILAS_REQUIEREN_ATENCION).map(ConsultoriosAdminServiceImpl::aResumen).toList(),
                requieren.size());
    }

    @Override
    @Transactional(readOnly = true)
    public List<PuntoMesResponse> consultoriosPorMes(int meses) {
        List<Fila> filas = situaciones.todos();
        Map<Long, List<Suscripcion>> periodos = suscripciones.periodosDe(filas.stream().map(f -> f.datos().id()).toList());
        LocalDate hoy = LocalDate.now(reloj.withZone(ZoneOffset.UTC));
        YearMonth actual = YearMonth.from(hoy);
        List<PuntoMesResponse> serie = new ArrayList<>();
        for (int atras = meses - 1; atras >= 0; atras--) {
            YearMonth mes = actual.minusMonths(atras);
            serie.add(new PuntoMesResponse(mes.toString(), atras == 0 ? activosHoy(filas) : activosAlCierre(periodos, mes.atEndOfMonth())));
        }
        return serie;
    }

    /** El mes en curso se cuenta al día de hoy (su cierre no llega) y con la misma definición de la tarjeta del panel. */
    private static long activosHoy(List<Fila> filas) {
        return filas.stream().filter(f -> !SIN_ESCRITURA.contains(f.estado().situacion())).count();
    }

    /** Un consultorio estaba activo al cierre de un mes si algún periodo no cancelado cubría ese día. */
    private static long activosAlCierre(Map<Long, List<Suscripcion>> periodos, LocalDate corte) {
        return periodos.values().stream()
                .filter(lista -> lista.stream().anyMatch(p -> !corte.isBefore(p.getFechaInicio()) && corte.isBefore(p.getFechaFin())))
                .count();
    }
}
