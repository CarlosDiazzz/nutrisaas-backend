package mx.nutrisaas.apppaciente.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import mx.nutrisaas.apppaciente.dto.PlanMovilResponse;
import mx.nutrisaas.apppaciente.dto.PlanMovilResponse.Alimento;
import mx.nutrisaas.apppaciente.dto.PlanMovilResponse.Aviso;
import mx.nutrisaas.apppaciente.dto.PlanMovilResponse.Dia;
import mx.nutrisaas.apppaciente.dto.PlanMovilResponse.Equivalente;
import mx.nutrisaas.apppaciente.dto.PlanMovilResponse.Plan;
import mx.nutrisaas.apppaciente.dto.PlanMovilResponse.TiempoEquivalentes;
import mx.nutrisaas.apppaciente.dto.PlanMovilResponse.TiempoMenu;
import mx.nutrisaas.apppaciente.service.PlanMovilService;
import mx.nutrisaas.catalogo.dto.GrupoResponse;
import mx.nutrisaas.catalogo.dto.SubgrupoResponse;
import mx.nutrisaas.catalogo.dto.TiempoComidaResponse;
import mx.nutrisaas.catalogo.service.CatalogoService;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.paciente.service.CuentaPacienteService;
import mx.nutrisaas.planes.domain.PlanAlimentacion;
import mx.nutrisaas.planes.dto.DistribucionResponse;
import mx.nutrisaas.planes.dto.MenuResponse;
import mx.nutrisaas.planes.service.MenuService;
import mx.nutrisaas.planes.service.PlanService;
import mx.nutrisaas.shared.bitacora.AccionBitacora;
import mx.nutrisaas.shared.bitacora.BitacoraService;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Arma la respuesta de la app con los mismos servicios del editor y del PDF (menú con porciones legibles y
 * avisos, distribución y catálogo): no recalcula nada.
 */
@Service
public class PlanMovilServiceImpl implements PlanMovilService {

    private static final String RECURSO = "PLAN";
    private static final int PRIMER_DIA = 1;
    private static final int ULTIMO_DIA = 7;

    private final CuentaPacienteService cuentas;
    private final ConsultorioService consultorios;
    private final PlanService planes;
    private final MenuService menus;
    private final CatalogoService catalogo;
    private final BitacoraService bitacora;

    public PlanMovilServiceImpl(
            CuentaPacienteService cuentas,
            ConsultorioService consultorios,
            PlanService planes,
            MenuService menus,
            CatalogoService catalogo,
            BitacoraService bitacora) {
        this.cuentas = cuentas;
        this.consultorios = consultorios;
        this.planes = planes;
        this.menus = menus;
        this.catalogo = catalogo;
        this.bitacora = bitacora;
    }

    @Override
    @Transactional(readOnly = true)
    public PlanMovilResponse obtenerPlanVigente() {
        Paciente paciente = cuentas.obtenerActivo(TenantContext.consultorioIdActual(), TenantContext.pacienteIdActual());
        ZoneId zona = consultorios.zonaHorariaActual();
        LocalDate hoy = consultorios.hoy();
        PlanAlimentacion plan = planes.vigenteDelPaciente(paciente.getConsultorioId(), paciente.getId(), hoy).orElse(null);
        if (plan == null) {
            return new PlanMovilResponse(null);
        }
        registrarConsulta(paciente, plan, hoy, zona);

        var requerimiento = planes.obtener(plan.getId());
        DistribucionResponse distribucion = planes.obtenerDistribucion(plan.getId());
        List<TiempoComidaResponse> tiempos = catalogo.listarTiemposComida();
        Map<String, BigDecimal> kcalPorTiempo = distribucion.energiaPorTiempo().stream()
                .collect(Collectors.toMap(DistribucionResponse.EnergiaPorTiempo::tiempoComida, DistribucionResponse.EnergiaPorTiempo::kcal));
        return new PlanMovilResponse(new Plan(
                plan.getId(),
                requerimiento.nombre(),
                requerimiento.kcalObjetivo(),
                requerimiento.proteinaPct(),
                requerimiento.lipidosPct(),
                requerimiento.hidratosPct(),
                requerimiento.vigenteDesde(),
                requerimiento.vigenteHasta(),
                dias(menus.obtener(plan.getId()), tiempos, kcalPorTiempo),
                equivalentes(distribucion, tiempos, kcalPorTiempo)));
    }

    private void registrarConsulta(Paciente paciente, PlanAlimentacion plan, LocalDate hoy, ZoneId zona) {
        bitacora.registrarUnaVezDesde(
                AccionBitacora.CONSULTAR_PLAN_MOVIL,
                TenantContext.usuarioIdActual(),
                paciente.getConsultorioId(),
                RECURSO,
                plan.getId(),
                hoy.atStartOfDay(zona).toInstant());
    }

    /** Siempre los 7 días; los tiempos de cada día en el orden del catálogo y solo los que tienen alimentos. */
    private static List<Dia> dias(MenuResponse menu, List<TiempoComidaResponse> tiempos, Map<String, BigDecimal> kcalPorTiempo) {
        List<Dia> dias = new ArrayList<>();
        for (int dia = PRIMER_DIA; dia <= ULTIMO_DIA; dia++) {
            int actual = dia;
            Map<String, MenuResponse.Tiempo> delDia = menu.tiempos().stream()
                    .filter(t -> t.diaSemana() == actual && !t.alimentos().isEmpty())
                    .collect(Collectors.toMap(MenuResponse.Tiempo::tiempoComida, t -> t));
            List<TiempoMenu> lista = tiempos.stream()
                    .filter(t -> delDia.containsKey(t.codigo()))
                    .map(t -> new TiempoMenu(
                            t.codigo(),
                            t.nombre(),
                            kcalPorTiempo.getOrDefault(t.codigo(), BigDecimal.ZERO),
                            delDia.get(t.codigo()).alimentos().stream().map(PlanMovilServiceImpl::aAlimento).toList()))
                    .toList();
            dias.add(new Dia(dia, lista));
        }
        return dias;
    }

    private static Alimento aAlimento(MenuResponse.Alimento alimento) {
        return new Alimento(
                alimento.nombre(),
                alimento.porcion(),
                alimento.avisos().stream().map(a -> new Aviso(a.sustancia(), a.tipo())).toList());
    }

    /** Por cada tiempo con equivalentes, sus subgrupos en el orden del catálogo. */
    private List<TiempoEquivalentes> equivalentes(
            DistribucionResponse distribucion, List<TiempoComidaResponse> tiempos, Map<String, BigDecimal> kcalPorTiempo) {
        Map<Short, String[]> subgrupos = new LinkedHashMap<>();
        for (GrupoResponse grupo : catalogo.listarGrupos()) {
            for (SubgrupoResponse subgrupo : grupo.subgrupos()) {
                subgrupos.put(subgrupo.id(), new String[] {subgrupo.nombre(), grupo.nombre()});
            }
        }
        Map<String, BigDecimal> celdas = distribucion.celdas().stream()
                .collect(Collectors.toMap(c -> c.tiempoComida() + "|" + c.subgrupoId(), DistribucionResponse.Celda::equivalentes));
        List<TiempoEquivalentes> resultado = new ArrayList<>();
        for (TiempoComidaResponse tiempo : tiempos) {
            List<Equivalente> filas = new ArrayList<>();
            subgrupos.forEach((id, nombres) -> {
                BigDecimal equivalentes = celdas.get(tiempo.codigo() + "|" + id);
                if (equivalentes != null && equivalentes.signum() > 0) {
                    filas.add(new Equivalente(nombres[0], nombres[1], equivalentes));
                }
            });
            if (!filas.isEmpty()) {
                resultado.add(new TiempoEquivalentes(
                        tiempo.codigo(), tiempo.nombre(), kcalPorTiempo.getOrDefault(tiempo.codigo(), BigDecimal.ZERO), filas));
            }
        }
        return resultado;
    }
}
