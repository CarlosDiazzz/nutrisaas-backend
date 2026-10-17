package mx.nutrisaas.planes.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import mx.nutrisaas.calculos.dominio.CalculoInvalidoException;
import mx.nutrisaas.catalogo.dto.AlimentoResponse;
import mx.nutrisaas.catalogo.dto.GrupoResponse;
import mx.nutrisaas.catalogo.dto.SubgrupoResponse;
import mx.nutrisaas.catalogo.dto.TiempoComidaResponse;
import mx.nutrisaas.catalogo.service.CatalogoService;
import mx.nutrisaas.paciente.service.AlergiaService;
import mx.nutrisaas.planes.domain.DistribucionEquivalente;
import mx.nutrisaas.planes.domain.MenuAlimento;
import mx.nutrisaas.planes.domain.PlanAlimentacion;
import mx.nutrisaas.planes.dto.CopiarDiaRequest;
import mx.nutrisaas.planes.dto.MenuRequest;
import mx.nutrisaas.planes.dto.MenuResponse;
import mx.nutrisaas.planes.mapper.FormatoPorcion;
import mx.nutrisaas.planes.repository.DistribucionRepository;
import mx.nutrisaas.planes.repository.MenuRepository;
import mx.nutrisaas.planes.repository.PlanRepository;
import mx.nutrisaas.planes.service.MenuService;
import mx.nutrisaas.planes.service.ReglasAlergenos;
import mx.nutrisaas.planes.service.ReglasAlergenos.Sustancia;
import mx.nutrisaas.shared.bitacora.AccionBitacora;
import mx.nutrisaas.shared.bitacora.BitacoraService;
import mx.nutrisaas.shared.bitacora.ResultadoBitacora;
import mx.nutrisaas.shared.exception.AccesoDenegadoException;
import mx.nutrisaas.shared.exception.ConflictoException;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MenuServiceImpl implements MenuService {

    private static final String RECURSO = "PLAN";
    private static final BigDecimal PASO_EQUIVALENTES = new BigDecimal("0.5");
    private static final int PRIMER_DIA = 1;
    private static final int ULTIMO_DIA = 7;

    private final PlanRepository planes;
    private final MenuRepository menus;
    private final DistribucionRepository distribuciones;
    private final CatalogoService catalogo;
    private final AlergiaService alergias;
    private final ReglasAlergenos reglasAlergenos;
    private final BitacoraService bitacora;

    public MenuServiceImpl(
            PlanRepository planes,
            MenuRepository menus,
            DistribucionRepository distribuciones,
            CatalogoService catalogo,
            AlergiaService alergias,
            ReglasAlergenos reglasAlergenos,
            BitacoraService bitacora) {
        this.planes = planes;
        this.menus = menus;
        this.distribuciones = distribuciones;
        this.catalogo = catalogo;
        this.alergias = alergias;
        this.reglasAlergenos = reglasAlergenos;
        this.bitacora = bitacora;
    }

    @Override
    @Transactional(readOnly = true)
    public MenuResponse obtener(Long planId) {
        return construir(buscar(planId));
    }

    @Override
    @Transactional
    public MenuResponse reemplazar(Long planId, MenuRequest solicitud) {
        PlanAlimentacion plan = buscarEditable(planId);
        Set<String> tiempos = codigosDeTiempo();
        Map<String, BigDecimal> sumados = new LinkedHashMap<>();
        for (MenuRequest.Elemento e : solicitud.elementos()) {
            if (!tiempos.contains(e.tiempoComida())) {
                throw new CalculoInvalidoException("Tiempo de comida desconocido: " + e.tiempoComida());
            }
            if (e.equivalentes().remainder(PASO_EQUIVALENTES).signum() != 0) {
                throw new CalculoInvalidoException("Los equivalentes deben ser múltiplos de 0.5.");
            }
            // La llave natural del menú no admite duplicados: se suman antes de guardar.
            sumados.merge(e.diaSemana() + "|" + e.tiempoComida() + "|" + e.alimentoId(), e.equivalentes(), BigDecimal::add);
        }
        List<MenuAlimento> filas = sumados.entrySet().stream().map(e -> aFila(plan, e.getKey(), e.getValue())).toList();
        validarAlimentos(planId, filas);

        menus.borrarDelPlan(planId);
        menus.saveAll(filas);
        menus.flush();
        registrar(plan);
        return construir(plan);
    }

    @Override
    @Transactional
    public MenuResponse copiarDia(Long planId, CopiarDiaRequest solicitud) {
        PlanAlimentacion plan = buscarEditable(planId);
        validarDia(solicitud.origen());
        solicitud.destinos().forEach(MenuServiceImpl::validarDia);
        if (solicitud.destinos().contains(solicitud.origen())) {
            throw new CalculoInvalidoException("El día de origen no puede ser también de destino.");
        }
        List<MenuAlimento> delOrigen = menus.buscarDelPlan(planId).stream()
                .filter(fila -> fila.getId().diaSemana() == solicitud.origen())
                .toList();
        Set<Short> destinos = solicitud.destinos().stream().map(Integer::shortValue).collect(Collectors.toSet());
        menus.borrarDias(planId, destinos);
        List<MenuAlimento> copias = new ArrayList<>();
        for (Short destino : destinos) {
            for (MenuAlimento fila : delOrigen) {
                copias.add(new MenuAlimento(
                        plan.getConsultorioId(), planId, destino, fila.getId().tiempoComida(), fila.getId().alimentoId(), fila.getEquivalentes()));
            }
        }
        menus.saveAll(copias);
        menus.flush();
        registrar(plan);
        return construir(plan);
    }

    // --- Validación

    private MenuAlimento aFila(PlanAlimentacion plan, String llave, BigDecimal equivalentes) {
        String[] partes = llave.split("\\|");
        return new MenuAlimento(
                plan.getConsultorioId(), plan.getId(), Short.parseShort(partes[0]), partes[1], Long.parseLong(partes[2]), equivalentes);
    }

    /** Existe, es del catálogo global o del consultorio y está activo (el ya usado en este menú puede haberse desactivado). */
    private void validarAlimentos(Long planId, List<MenuAlimento> filas) {
        Set<Long> ids = filas.stream().map(f -> f.getId().alimentoId()).collect(Collectors.toSet());
        Map<Long, AlimentoResponse> accesibles = catalogo.alimentosAccesibles(ids);
        Set<Long> yaEnElMenu = menus.buscarDelPlan(planId).stream().map(f -> f.getId().alimentoId()).collect(Collectors.toSet());
        for (Long id : ids) {
            AlimentoResponse alimento = accesibles.get(id);
            if (alimento == null || (!alimento.activo() && !yaEnElMenu.contains(id))) {
                throw new CalculoInvalidoException("El alimento " + id + " no existe o está desactivado.");
            }
        }
    }

    private static void validarDia(Integer dia) {
        if (dia == null || dia < PRIMER_DIA || dia > ULTIMO_DIA) {
            throw new CalculoInvalidoException("El día debe ir de 1 (lunes) a 7 (domingo).");
        }
    }

    // --- Respuesta

    private MenuResponse construir(PlanAlimentacion plan) {
        List<MenuAlimento> filas = menus.buscarDelPlan(plan.getId());
        List<DistribucionEquivalente> distribucion = distribuciones.buscarDelPlan(plan.getId());
        Map<Long, AlimentoResponse> alimentos =
                catalogo.alimentosAccesibles(filas.stream().map(f -> f.getId().alimentoId()).collect(Collectors.toSet()));
        List<Sustancia> sustancias = plan.getPacienteId() == null
                ? List.of()
                : alergias.listar(plan.getPacienteId()).stream().map(a -> new Sustancia(a.sustancia(), a.tipo())).toList();
        Map<Short, String> nombresDeSubgrupo = catalogo.listarGrupos().stream()
                .flatMap(grupo -> grupo.subgrupos().stream())
                .collect(Collectors.toMap(SubgrupoResponse::id, SubgrupoResponse::nombre));

        Map<String, BigDecimal> distribuidos = new TreeMap<>();
        for (DistribucionEquivalente d : distribucion) {
            distribuidos.put(d.getId().tiempoComida() + "|" + d.getId().subgrupoId(), d.getEquivalentes());
        }
        List<MenuResponse.Tiempo> tiempos = new ArrayList<>();
        for (int dia = PRIMER_DIA; dia <= ULTIMO_DIA; dia++) {
            for (TiempoComidaResponse tiempo : catalogo.listarTiemposComida()) {
                List<MenuAlimento> delTiempo = delTiempo(filas, dia, tiempo.codigo());
                List<MenuResponse.Alimento> items = new ArrayList<>();
                Map<Short, BigDecimal> usados = new TreeMap<>();
                for (MenuAlimento fila : delTiempo) {
                    AlimentoResponse alimento = alimentos.get(fila.getId().alimentoId());
                    if (alimento == null) {
                        continue;
                    }
                    usados.merge(alimento.subgrupo().id(), fila.getEquivalentes(), BigDecimal::add);
                    items.add(aItem(fila, alimento, sustancias));
                }
                items.sort(Comparator.comparing(MenuResponse.Alimento::nombre));
                List<MenuResponse.Contador> contadores = contadores(tiempo.codigo(), usados, distribuidos, nombresDeSubgrupo);
                if (!items.isEmpty() || !contadores.isEmpty()) {
                    tiempos.add(new MenuResponse.Tiempo(dia, tiempo.codigo(), items, contadores));
                }
            }
        }
        return new MenuResponse(tiempos);
    }

    private MenuResponse.Alimento aItem(MenuAlimento fila, AlimentoResponse alimento, List<Sustancia> sustancias) {
        List<MenuResponse.AvisoAlergia> avisos = reglasAlergenos
                .avisos(sustancias, alimento.nombre(), alimento.subgrupo().nombre())
                .stream()
                .map(a -> new MenuResponse.AvisoAlergia(a.sustancia(), a.tipo().name()))
                .toList();
        return new MenuResponse.Alimento(
                alimento.id(),
                alimento.nombre(),
                fila.getEquivalentes(),
                FormatoPorcion.formatear(alimento.cantidad(), fila.getEquivalentes(), alimento.unidad().nombre()),
                alimento.cantidad(),
                alimento.unidad().nombre(),
                alimento.subgrupo().id(),
                alimento.activo(),
                avisos);
    }

    private static List<MenuAlimento> delTiempo(List<MenuAlimento> filas, int dia, String tiempo) {
        return filas.stream()
                .filter(f -> f.getId().diaSemana() == dia && f.getId().tiempoComida().equals(tiempo))
                .toList();
    }

    private static List<MenuResponse.Contador> contadores(
            String tiempo, Map<Short, BigDecimal> usados, Map<String, BigDecimal> distribuidos, Map<Short, String> nombres) {
        Set<Short> subgrupos = new HashSet<>(usados.keySet());
        distribuidos.keySet().stream()
                .filter(llave -> llave.startsWith(tiempo + "|"))
                .map(llave -> Short.parseShort(llave.substring(tiempo.length() + 1)))
                .forEach(subgrupos::add);
        return subgrupos.stream()
                .sorted()
                .map(id -> new MenuResponse.Contador(
                        id,
                        nombres.get(id),
                        usados.getOrDefault(id, BigDecimal.ZERO),
                        distribuidos.getOrDefault(tiempo + "|" + id, BigDecimal.ZERO)))
                .toList();
    }

    // --- Acceso

    private Set<String> codigosDeTiempo() {
        return catalogo.listarTiemposComida().stream().map(TiempoComidaResponse::codigo).collect(Collectors.toSet());
    }

    private PlanAlimentacion buscar(Long id) {
        return planes.findByIdAndConsultorioId(id, TenantContext.consultorioIdActual())
                .orElseThrow(() -> new RecursoNoEncontradoException("Plan no encontrado."));
    }

    private PlanAlimentacion buscarEditable(Long id) {
        PlanAlimentacion plan = buscar(id);
        if (!plan.puedeModificarla(TenantContext.usuarioIdActual())) {
            throw new AccesoDenegadoException(PlanServiceImpl.MENSAJE_SOLO_AUTOR);
        }
        if (!plan.esEditable()) {
            throw new ConflictoException(PlanServiceImpl.MENSAJE_PLAN_ACTIVO);
        }
        return plan;
    }

    private void registrar(PlanAlimentacion plan) {
        bitacora.registrarAlConfirmar(
                AccionBitacora.EDITAR_PLAN,
                ResultadoBitacora.EXITO,
                TenantContext.usuarioIdActual(),
                plan.getConsultorioId(),
                RECURSO,
                plan.getId());
    }
}
