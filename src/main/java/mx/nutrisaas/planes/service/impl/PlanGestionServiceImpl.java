package mx.nutrisaas.planes.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import mx.nutrisaas.calculos.dominio.CalculoInvalidoException;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.nutriologo.dto.NutriologoResumenResponse;
import mx.nutrisaas.nutriologo.service.NutriologoService;
import mx.nutrisaas.paciente.service.PacienteService;
import mx.nutrisaas.planes.domain.EstadoPlan;
import mx.nutrisaas.planes.domain.PlanAlimentacion;
import mx.nutrisaas.planes.domain.TipoPlan;
import mx.nutrisaas.planes.dto.DuplicarPlanRequest;
import mx.nutrisaas.planes.dto.PlanListadoResponse;
import mx.nutrisaas.planes.dto.PlanResponse;
import mx.nutrisaas.planes.mapper.PlanMapper;
import mx.nutrisaas.planes.repository.PlanRepository;
import mx.nutrisaas.planes.service.DuplicadorPlan;
import mx.nutrisaas.planes.service.PlanGestionService;
import mx.nutrisaas.shared.bitacora.AccionBitacora;
import mx.nutrisaas.shared.bitacora.BitacoraService;
import mx.nutrisaas.shared.bitacora.ResultadoBitacora;
import mx.nutrisaas.shared.dto.PaginaResponse;
import mx.nutrisaas.shared.exception.AccesoDenegadoException;
import mx.nutrisaas.shared.exception.ConflictoException;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlanGestionServiceImpl implements PlanGestionService {

    private static final String FORMULA_INICIAL = "MIFFLIN_ST_JEOR";
    private static final BigDecimal FACTOR_INICIAL = new BigDecimal("1.55");
    private static final BigDecimal KCAL_INICIALES = new BigDecimal("2000");
    private static final BigDecimal PROTEINA_INICIAL = new BigDecimal("20");
    private static final BigDecimal LIPIDOS_INICIALES = new BigDecimal("30");
    private static final BigDecimal CIEN = BigDecimal.valueOf(100);
    private static final String RECURSO = "PLAN";

    private final PlanRepository planes;
    private final PacienteService pacientes;
    private final NutriologoService nutriologos;
    private final ConsultorioService consultorio;
    private final DuplicadorPlan duplicador;
    private final BitacoraService bitacora;
    private final PlanMapper mapper;

    public PlanGestionServiceImpl(
            PlanRepository planes,
            PacienteService pacientes,
            NutriologoService nutriologos,
            ConsultorioService consultorio,
            DuplicadorPlan duplicador,
            BitacoraService bitacora,
            PlanMapper mapper) {
        this.planes = planes;
        this.pacientes = pacientes;
        this.nutriologos = nutriologos;
        this.consultorio = consultorio;
        this.duplicador = duplicador;
        this.bitacora = bitacora;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public PaginaResponse<PlanListadoResponse> listar(TipoPlan tipo, String texto, int pagina, int tamano) {
        String limpio = texto == null ? "" : texto.trim().toLowerCase(Locale.ROOT);
        var resultado = planes.listar(
                TenantContext.consultorioIdActual(),
                tipo == TipoPlan.PLANTILLA,
                escaparComodines(limpio),
                PageRequest.of(pagina, tamano));
        Map<Long, String> pacientesPorId = pacientes.nombresCompletos(
                resultado.getContent().stream().map(PlanAlimentacion::getPacienteId).filter(java.util.Objects::nonNull).toList());
        Map<Long, String> autores = nutriologos.listarDelConsultorio().stream()
                .collect(Collectors.toMap(NutriologoResumenResponse::id, NutriologoResumenResponse::nombreCompleto));
        LocalDate hoy = consultorio.hoy();
        Long yo = TenantContext.usuarioIdActual();
        return PaginaResponse.de(resultado, plan -> aListado(plan, hoy, yo, pacientesPorId, autores));
    }

    @Override
    @Transactional
    public PlanResponse crearPlantilla(String nombre) {
        PlanAlimentacion plantilla = new PlanAlimentacion(
                TenantContext.consultorioIdActual(), null, TenantContext.usuarioIdActual(), null);
        plantilla.actualizarRequerimiento(
                nombre.trim(), null, FORMULA_INICIAL, FACTOR_INICIAL, KCAL_INICIALES, PROTEINA_INICIAL, LIPIDOS_INICIALES);
        planes.saveAndFlush(plantilla);
        registrar(AccionBitacora.CREAR_PLAN, plantilla);
        return mapper.aResponse(plantilla, consultorio.hoy(), TenantContext.usuarioIdActual());
    }

    @Override
    @Transactional
    public PlanResponse duplicar(Long id, DuplicarPlanRequest solicitud) {
        boolean comoPlantilla = Boolean.TRUE.equals(solicitud.comoPlantilla());
        if (comoPlantilla == (solicitud.pacienteId() != null)) {
            throw new CalculoInvalidoException("Indica comoPlantilla o pacienteId, solo uno de los dos.");
        }
        PlanAlimentacion origen = buscar(id);
        PlanAlimentacion copia = comoPlantilla
                ? duplicador.comoPlantilla(origen, solicitud.nombre())
                : duplicador.paraPaciente(origen, solicitud.pacienteId(), solicitud.nombre());
        return mapper.aResponse(copia, consultorio.hoy(), TenantContext.usuarioIdActual());
    }

    @Override
    @Transactional
    public void eliminar(Long id) {
        PlanAlimentacion plan = buscar(id);
        if (!plan.puedeModificarla(TenantContext.usuarioIdActual())) {
            throw new AccesoDenegadoException(PlanServiceImpl.MENSAJE_SOLO_AUTOR);
        }
        if (!plan.esEditable()) {
            throw new ConflictoException("Un plan activado o finalizado no se puede eliminar: forma parte del historial del paciente.");
        }
        planes.delete(plan);
        planes.flush();
        registrar(AccionBitacora.ELIMINAR_PLAN, plan);
    }

    private PlanListadoResponse aListado(
            PlanAlimentacion plan, LocalDate hoy, Long yo, Map<Long, String> pacientesPorId, Map<Long, String> autores) {
        EstadoPlan estado = plan.estado(hoy);
        return new PlanListadoResponse(
                plan.getId(),
                plan.getNombre(),
                estado,
                estado.etiqueta(),
                estado.variante(),
                plan.getPacienteId(),
                plan.getPacienteId() == null ? null : pacientesPorId.get(plan.getPacienteId()),
                plan.getKcalObjetivo(),
                plan.getProteinaPct(),
                plan.getLipidosPct(),
                CIEN.subtract(plan.getProteinaPct()).subtract(plan.getLipidosPct()),
                plan.getVigenteDesde(),
                plan.getVigenteHasta(),
                plan.getActualizadoEn(),
                plan.getNutriologoId(),
                autores.get(plan.getNutriologoId()),
                plan.getNutriologoId().equals(yo));
    }

    private PlanAlimentacion buscar(Long id) {
        return planes.findByIdAndConsultorioId(id, TenantContext.consultorioIdActual())
                .orElseThrow(() -> new RecursoNoEncontradoException("Plan no encontrado."));
    }

    // % y _ son comodines de LIKE: se escapan para que se busquen como texto.
    private static String escaparComodines(String texto) {
        return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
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
}
