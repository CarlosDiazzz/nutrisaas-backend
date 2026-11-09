package mx.nutrisaas.planes.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import mx.nutrisaas.calculos.dominio.AporteNutricional;
import mx.nutrisaas.calculos.dominio.CalculadoraDistribucion;
import mx.nutrisaas.calculos.dominio.CalculadoraDistribucion.Adecuacion;
import mx.nutrisaas.calculos.dominio.CalculadoraDistribucion.Celda;
import mx.nutrisaas.calculos.dominio.CalculadoraEnergia;
import mx.nutrisaas.calculos.dominio.CalculoInvalidoException;
import mx.nutrisaas.calculos.dominio.CatalogoFormulasGeb;
import mx.nutrisaas.calculos.dominio.DistribucionMacros;
import mx.nutrisaas.calculos.dto.RequerimientoRequest;
import mx.nutrisaas.calculos.dto.RequerimientoResponse;
import mx.nutrisaas.calculos.service.CalculoRequerimientoService;
import mx.nutrisaas.catalogo.dto.GrupoResponse;
import mx.nutrisaas.catalogo.dto.SubgrupoResponse;
import mx.nutrisaas.catalogo.service.CatalogoService;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.consulta.service.ConsultaService;
import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.paciente.dto.NivelActividadResponse;
import mx.nutrisaas.paciente.service.ExpedienteService;
import mx.nutrisaas.paciente.service.PacienteService;
import mx.nutrisaas.planes.domain.DistribucionEquivalente;
import mx.nutrisaas.planes.domain.PlanAlimentacion;
import mx.nutrisaas.planes.dto.DistribucionRequest;
import mx.nutrisaas.planes.dto.DistribucionResponse;
import mx.nutrisaas.planes.dto.PlanCrearRequest;
import mx.nutrisaas.planes.dto.PlanRequerimientoRequest;
import mx.nutrisaas.planes.dto.PlanResponse;
import mx.nutrisaas.planes.dto.PlanResumenResponse;
import mx.nutrisaas.planes.mapper.PlanMapper;
import mx.nutrisaas.planes.repository.DistribucionRepository;
import mx.nutrisaas.planes.repository.PlanRepository;
import mx.nutrisaas.planes.service.DuplicadorPlan;
import mx.nutrisaas.planes.service.AvisoPlanActivado;
import mx.nutrisaas.planes.service.PlanService;
import mx.nutrisaas.shared.bitacora.AccionBitacora;
import mx.nutrisaas.shared.bitacora.BitacoraService;
import mx.nutrisaas.shared.bitacora.ResultadoBitacora;
import mx.nutrisaas.shared.concurrencia.ReintentoPorConflicto;
import mx.nutrisaas.shared.exception.AccesoDenegadoException;
import mx.nutrisaas.shared.exception.ConflictoException;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.exception.ReglaDeNegocioException;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class PlanServiceImpl implements PlanService {

    static final String MENSAJE_SOLO_AUTOR = "Solo quien creó la plantilla puede modificarla.";
    static final String MENSAJE_PLAN_ACTIVO = "El plan ya está activo; duplícalo para hacer cambios.";
    private static final String RECURSO = "PLAN";
    private static final String FORMULA_POR_DEFECTO = "MIFFLIN_ST_JEOR";
    private static final BigDecimal FACTOR_SIN_NIVEL = new BigDecimal("1.55");
    private static final BigDecimal PROTEINA_POR_DEFECTO = new BigDecimal("20");
    private static final BigDecimal LIPIDOS_POR_DEFECTO = new BigDecimal("30");
    private static final BigDecimal PASO_EQUIVALENTES = new BigDecimal("0.5");
    private static final int DECIMALES = 1;

    private final PlanRepository planes;
    private final DistribucionRepository distribuciones;
    private final PacienteService pacientes;
    private final ConsultaService consultas;
    private final ExpedienteService expedientes;
    private final CalculoRequerimientoService calculo;
    private final CatalogoService catalogo;
    private final ConsultorioService consultorio;
    private final CatalogoFormulasGeb formulas;
    private final BitacoraService bitacora;
    private final ReintentoPorConflicto reintento;
    private final TransactionTemplate transaccion;
    private final PlanMapper mapper;
    private final DuplicadorPlan duplicador;
    private final AvisoPlanActivado avisoPlanActivado;

    public PlanServiceImpl(
            PlanRepository planes,
            DistribucionRepository distribuciones,
            PacienteService pacientes,
            ConsultaService consultas,
            ExpedienteService expedientes,
            CalculoRequerimientoService calculo,
            CatalogoService catalogo,
            ConsultorioService consultorio,
            CatalogoFormulasGeb formulas,
            BitacoraService bitacora,
            ReintentoPorConflicto reintento,
            TransactionTemplate transaccion,
            PlanMapper mapper,
            DuplicadorPlan duplicador,
            AvisoPlanActivado avisoPlanActivado) {
        this.planes = planes;
        this.distribuciones = distribuciones;
        this.pacientes = pacientes;
        this.consultas = consultas;
        this.expedientes = expedientes;
        this.calculo = calculo;
        this.catalogo = catalogo;
        this.consultorio = consultorio;
        this.formulas = formulas;
        this.bitacora = bitacora;
        this.reintento = reintento;
        this.transaccion = transaccion;
        this.mapper = mapper;
        this.duplicador = duplicador;
        this.avisoPlanActivado = avisoPlanActivado;
    }

    @Override
    @Transactional
    public PlanResponse crear(Long pacienteId, PlanCrearRequest solicitud) {
        if (solicitud.plantillaId() != null) {
            PlanAlimentacion plantilla = planes
                    .findByIdAndConsultorioId(solicitud.plantillaId(), TenantContext.consultorioIdActual())
                    .filter(PlanAlimentacion::esPlantilla)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Plantilla no encontrada."));
            return responder(duplicador.paraPaciente(plantilla, pacienteId, solicitud.nombre().trim()));
        }
        Paciente paciente = pacientes.obtenerDelConsultorio(pacienteId);
        BigDecimal factor = expedientes
                .nivelActividad(pacienteId)
                .map(NivelActividadResponse::factorSugerido)
                .orElse(FACTOR_SIN_NIVEL);
        RequerimientoResponse base = calculo.calcular(new RequerimientoRequest(
                pacienteId, solicitud.consultaId(), FORMULA_POR_DEFECTO, factor, null, null, null));

        PlanAlimentacion plan = new PlanAlimentacion(
                paciente.getConsultorioId(), pacienteId, TenantContext.usuarioIdActual(), base.consultaId());
        plan.actualizarRequerimiento(
                solicitud.nombre().trim(),
                base.consultaId(),
                FORMULA_POR_DEFECTO,
                factor,
                base.get().setScale(0, RoundingMode.HALF_UP).max(DistribucionMacros.KCAL_MINIMAS).min(DistribucionMacros.KCAL_MAXIMAS),
                PROTEINA_POR_DEFECTO,
                LIPIDOS_POR_DEFECTO);
        planes.saveAndFlush(plan);
        registrar(AccionBitacora.CREAR_PLAN, plan);
        return responder(plan);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanResumenResponse> listarDelPaciente(Long pacienteId) {
        pacientes.obtenerDelConsultorio(pacienteId);
        LocalDate hoy = hoy();
        return planes.listarDelPaciente(pacienteId, TenantContext.consultorioIdActual()).stream()
                .map(plan -> mapper.aResumen(plan, hoy))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PlanResponse obtener(Long id) {
        return responder(buscar(id));
    }

    @Override
    @Transactional
    public PlanResponse actualizarRequerimiento(Long id, PlanRequerimientoRequest solicitud) {
        PlanAlimentacion plan = buscarEditable(id);
        // Las reglas duras del dominio: fórmula conocida, factor 1.00–2.50, kcal 600–6000 y suma < 100.
        formulas.porCodigo(solicitud.formulaGeb());
        CalculadoraEnergia.validarFactor(solicitud.factorActividad());
        new DistribucionMacros(solicitud.kcalObjetivo(), solicitud.proteinaPct(), solicitud.lipidosPct());
        Long consultaId = plan.getConsultaId();
        if (solicitud.consultaId() != null && !plan.esPlantilla()) {
            consultaId = consultas.medicionParaCalculo(plan.getPacienteId(), solicitud.consultaId()).consultaId();
        }
        plan.actualizarRequerimiento(
                solicitud.nombre().trim(),
                consultaId,
                solicitud.formulaGeb(),
                solicitud.factorActividad(),
                solicitud.kcalObjetivo(),
                solicitud.proteinaPct(),
                solicitud.lipidosPct());
        planes.saveAndFlush(plan);
        registrar(AccionBitacora.EDITAR_PLAN, plan);
        return responder(plan);
    }

    @Override
    @Transactional(readOnly = true)
    public DistribucionResponse obtenerDistribucion(Long id) {
        PlanAlimentacion plan = buscar(id);
        return aResponse(plan, distribuciones.buscarDelPlan(id).stream().map(PlanServiceImpl::aCelda).toList());
    }

    @Override
    @Transactional
    public DistribucionResponse reemplazarDistribucion(Long id, DistribucionRequest solicitud) {
        PlanAlimentacion plan = buscarEditable(id);
        List<Celda> celdas = validarCeldas(solicitud);
        distribuciones.borrarDelPlan(id);
        distribuciones.saveAll(celdas.stream()
                .map(celda -> new DistribucionEquivalente(
                        plan.getConsultorioId(), id, celda.tiempoComida(), celda.subgrupoId(), celda.equivalentes()))
                .toList());
        distribuciones.flush();
        registrar(AccionBitacora.EDITAR_PLAN, plan);
        return aResponse(plan, celdas);
    }

    @Override
    public PlanResponse activar(Long id, LocalDate desde) {
        // El reintento envuelve a la transacción: tras un deadlock la transacción ya no sirve.
        return reintento.ejecutar(() -> transaccion.execute(estado -> activarEnTransaccion(id, desde)));
    }

    private PlanResponse activarEnTransaccion(Long id, LocalDate desde) {
        PlanAlimentacion plan = buscar(id);
        if (plan.esPlantilla()) {
            throw new ReglaDeNegocioException("Una plantilla no se activa; crea un plan para un paciente.");
        }
        if (!plan.esEditable()) {
            throw new ConflictoException(MENSAJE_PLAN_ACTIVO);
        }
        if (!distribuciones.existeEnElPlan(id)) {
            throw new ReglaDeNegocioException("Agrega equivalentes a la distribución antes de activar el plan.");
        }
        List<PlanAlimentacion> queRigen = planes.bloquearQueRigenDesde(
                plan.getPacienteId(), plan.getConsultorioId(), id, desde);
        for (PlanAlimentacion anterior : queRigen) {
            if (!anterior.getVigenteDesde().isBefore(desde)) {
                throw new ConflictoException("El paciente ya tiene un plan que empieza el "
                        + anterior.getVigenteDesde() + " o después; elige una fecha posterior.");
            }
            anterior.cerrar(desde.minusDays(1));
            // Primero se cierra el anterior: la restricción planes_un_vigente se revisa fila por fila al escribir.
            planes.saveAndFlush(anterior);
        }
        plan.activar(desde);
        planes.saveAndFlush(plan);
        registrar(AccionBitacora.ACTIVAR_PLAN, plan);
        // En la misma transacción: el push sale solo si la activación se confirma.
        avisoPlanActivado.avisar(plan, pacientes.obtenerDelConsultorio(plan.getPacienteId()));
        return responder(plan);
    }

    // --- Validación y cálculo de la cuadrícula

    private List<Celda> validarCeldas(DistribucionRequest solicitud) {
        Set<String> tiempos = catalogo.listarTiemposComida().stream()
                .map(tiempo -> tiempo.codigo())
                .collect(Collectors.toSet());
        Set<Short> subgrupos = aportePorSubgrupo().keySet();
        Set<String> vistas = new HashSet<>();
        List<Celda> celdas = new ArrayList<>();
        for (DistribucionRequest.Celda celda : solicitud.celdas()) {
            if (!tiempos.contains(celda.tiempoComida())) {
                throw new CalculoInvalidoException("Tiempo de comida desconocido: " + celda.tiempoComida());
            }
            if (!subgrupos.contains(celda.subgrupoId())) {
                throw new CalculoInvalidoException("Subgrupo desconocido: " + celda.subgrupoId());
            }
            if (!vistas.add(celda.tiempoComida() + "/" + celda.subgrupoId())) {
                throw new CalculoInvalidoException("La celda " + celda.tiempoComida() + " / " + celda.subgrupoId() + " viene repetida.");
            }
            if (celda.equivalentes().remainder(PASO_EQUIVALENTES).signum() != 0) {
                throw new CalculoInvalidoException("Los equivalentes deben ser múltiplos de 0.5.");
            }
            if (celda.equivalentes().signum() > 0) {
                celdas.add(new Celda(celda.tiempoComida(), celda.subgrupoId(), celda.equivalentes()));
            }
        }
        return celdas;
    }

    private DistribucionResponse aResponse(PlanAlimentacion plan, List<Celda> celdas) {
        var objetivo = new DistribucionMacros(plan.getKcalObjetivo(), plan.getProteinaPct(), plan.getLipidosPct());
        var resultado = CalculadoraDistribucion.calcular(celdas, aportePorSubgrupo(), objetivo);
        Map<String, Integer> ordenTiempos = new LinkedHashMap<>();
        catalogo.listarTiemposComida().forEach(tiempo -> ordenTiempos.put(tiempo.codigo(), (int) tiempo.orden()));

        List<DistribucionResponse.Celda> celdasOrdenadas = celdas.stream()
                .sorted(Comparator.comparing((Celda c) -> c.subgrupoId())
                        .thenComparing(c -> ordenTiempos.getOrDefault(c.tiempoComida(), 99)))
                .map(c -> new DistribucionResponse.Celda(c.tiempoComida(), c.subgrupoId(), c.equivalentes()))
                .toList();
        List<DistribucionResponse.Fila> filas = resultado.equivalentesPorSubgrupo().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(e -> new DistribucionResponse.Fila(e.getKey(), e.getValue(), a1(resultado.kcalPorSubgrupo().get(e.getKey()))))
                .toList();
        List<DistribucionResponse.EnergiaPorTiempo> porTiempo = resultado.kcalPorTiempo().entrySet().stream()
                .sorted(Comparator.comparing(e -> ordenTiempos.getOrDefault(e.getKey(), 99)))
                .map(e -> new DistribucionResponse.EnergiaPorTiempo(e.getKey(), a1(e.getValue())))
                .toList();
        var total = resultado.total();
        return new DistribucionResponse(
                celdasOrdenadas,
                filas,
                porTiempo,
                new DistribucionResponse.Totales(a1(total.energiaKcal()), a1(total.proteinaG()), a1(total.lipidosG()), a1(total.hidratosG())),
                new DistribucionResponse.Adecuaciones(
                        adecuacion(resultado.energia()),
                        adecuacion(resultado.proteina()),
                        adecuacion(resultado.lipidos()),
                        adecuacion(resultado.hidratos())));
    }

    private Map<Short, AporteNutricional> aportePorSubgrupo() {
        Map<Short, AporteNutricional> aporte = new LinkedHashMap<>();
        for (GrupoResponse grupo : catalogo.listarGrupos()) {
            for (SubgrupoResponse s : grupo.subgrupos()) {
                aporte.put(s.id(), new AporteNutricional(s.energiaKcal(), s.proteinaG(), s.lipidosG(), s.hidratosG()));
            }
        }
        return aporte;
    }

    private static Celda aCelda(DistribucionEquivalente fila) {
        return new Celda(fila.getId().tiempoComida(), fila.getId().subgrupoId(), fila.getEquivalentes());
    }

    private static DistribucionResponse.Adecuacion adecuacion(Adecuacion a) {
        return new DistribucionResponse.Adecuacion(a1(a.real()), a1(a.objetivo()), a1(a.porcentaje()), a.esAdecuada());
    }

    private static BigDecimal a1(BigDecimal valor) {
        return valor.setScale(DECIMALES, RoundingMode.HALF_UP);
    }

    // --- Acceso

    private PlanAlimentacion buscar(Long id) {
        return planes.findByIdAndConsultorioId(id, TenantContext.consultorioIdActual())
                .orElseThrow(() -> new RecursoNoEncontradoException("Plan no encontrado."));
    }

    private PlanResponse responder(PlanAlimentacion plan) {
        return mapper.aResponse(plan, hoy(), TenantContext.usuarioIdActual());
    }

    private PlanAlimentacion buscarEditable(Long id) {
        PlanAlimentacion plan = buscar(id);
        if (!plan.puedeModificarla(TenantContext.usuarioIdActual())) {
            throw new AccesoDenegadoException(MENSAJE_SOLO_AUTOR);
        }
        if (!plan.esEditable()) {
            throw new ConflictoException(MENSAJE_PLAN_ACTIVO);
        }
        return plan;
    }

    private LocalDate hoy() {
        return consultorio.hoy();
    }

    private void registrar(AccionBitacora accion, PlanAlimentacion plan) {
        bitacora.registrarAlConfirmar(
                accion,
                ResultadoBitacora.EXITO,
                TenantContext.usuarioIdActual(),
                plan.getConsultorioId(),
                RECURSO,
                plan.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<PlanAlimentacion> vigenteDelPaciente(Long consultorioId, Long pacienteId, LocalDate hoy) {
        return planes.buscarVigente(pacienteId, consultorioId, hoy);
    }
}
