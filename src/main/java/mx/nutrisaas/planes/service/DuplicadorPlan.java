package mx.nutrisaas.planes.service;

import java.math.BigDecimal;
import java.util.List;
import mx.nutrisaas.consulta.service.ConsultaService;
import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.paciente.dto.NivelActividadResponse;
import mx.nutrisaas.paciente.service.ExpedienteService;
import mx.nutrisaas.paciente.service.PacienteService;
import mx.nutrisaas.planes.domain.DistribucionEquivalente;
import mx.nutrisaas.planes.domain.MenuAlimento;
import mx.nutrisaas.planes.domain.PlanAlimentacion;
import mx.nutrisaas.planes.repository.DistribucionRepository;
import mx.nutrisaas.planes.repository.MenuRepository;
import mx.nutrisaas.planes.repository.PlanRepository;
import mx.nutrisaas.shared.bitacora.AccionBitacora;
import mx.nutrisaas.shared.bitacora.BitacoraService;
import mx.nutrisaas.shared.bitacora.ResultadoBitacora;
import mx.nutrisaas.shared.exception.ReglaDeNegocioException;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Única implementación de «copiar un plan»: la usan duplicar, crear un borrador desde una plantilla y «Guardar como
 * plantilla». Copia energía, porcentajes, distribución y menú; el plan nuevo nace sin vigencia y su autor es quien copia.
 */
@Component
public class DuplicadorPlan {

    static final int LARGO_MAXIMO_NOMBRE = 120;
    private static final String SUFIJO_COPIA = " (copia)";
    private static final String FORMULA_POR_DEFECTO = "MIFFLIN_ST_JEOR";
    private static final BigDecimal FACTOR_SIN_NIVEL = new BigDecimal("1.55");
    private static final String RECURSO = "PLAN";

    private final PlanRepository planes;
    private final DistribucionRepository distribuciones;
    private final MenuRepository menus;
    private final PacienteService pacientes;
    private final ConsultaService consultas;
    private final ExpedienteService expedientes;
    private final BitacoraService bitacora;

    public DuplicadorPlan(
            PlanRepository planes,
            DistribucionRepository distribuciones,
            MenuRepository menus,
            PacienteService pacientes,
            ConsultaService consultas,
            ExpedienteService expedientes,
            BitacoraService bitacora) {
        this.planes = planes;
        this.distribuciones = distribuciones;
        this.menus = menus;
        this.pacientes = pacientes;
        this.consultas = consultas;
        this.expedientes = expedientes;
        this.bitacora = bitacora;
    }

    /** Copia el plan como plantilla del consultorio (sin paciente, consulta ni vigencia). */
    @Transactional
    public PlanAlimentacion comoPlantilla(PlanAlimentacion origen, String nombre) {
        PlanAlimentacion copia = new PlanAlimentacion(
                origen.getConsultorioId(), null, TenantContext.usuarioIdActual(), null);
        copia.actualizarRequerimiento(
                nombreDeLaCopia(origen, nombre),
                null,
                origen.getFormulaGeb(),
                origen.getFactorActividad(),
                origen.getKcalObjetivo(),
                origen.getProteinaPct(),
                origen.getLipidosPct());
        return guardar(origen, copia);
    }

    /**
     * Copia el plan como borrador de un paciente. La fórmula y el factor salen del paciente (Mifflin-St Jeor y el
     * factor de su nivel de actividad) y la consulta base es la más reciente; si se copia un plan del mismo paciente
     * se conservan los suyos.
     */
    @Transactional
    public PlanAlimentacion paraPaciente(PlanAlimentacion origen, Long pacienteId, String nombre) {
        Paciente paciente = pacientes.obtenerDelConsultorio(pacienteId);
        if (!paciente.estaActivo()) {
            throw new ReglaDeNegocioException("El paciente está dado de baja; no se le pueden crear planes.");
        }
        boolean mismoPaciente = pacienteId.equals(origen.getPacienteId());
        Long consultaId = mismoPaciente && origen.getConsultaId() != null
                ? origen.getConsultaId()
                : consultas.medicionParaCalculo(pacienteId, null).consultaId();
        String formula = mismoPaciente ? origen.getFormulaGeb() : FORMULA_POR_DEFECTO;
        BigDecimal factor = mismoPaciente
                ? origen.getFactorActividad()
                : expedientes.nivelActividad(pacienteId).map(NivelActividadResponse::factorSugerido).orElse(FACTOR_SIN_NIVEL);

        PlanAlimentacion copia = new PlanAlimentacion(
                origen.getConsultorioId(), pacienteId, TenantContext.usuarioIdActual(), consultaId);
        copia.actualizarRequerimiento(
                nombreDeLaCopia(origen, nombre),
                consultaId,
                formula,
                factor,
                origen.getKcalObjetivo(),
                origen.getProteinaPct(),
                origen.getLipidosPct());
        return guardar(origen, copia);
    }

    private PlanAlimentacion guardar(PlanAlimentacion origen, PlanAlimentacion copia) {
        planes.saveAndFlush(copia);
        List<DistribucionEquivalente> distribucion = distribuciones.buscarDelPlan(origen.getId());
        distribuciones.saveAll(distribucion.stream()
                .map(d -> new DistribucionEquivalente(
                        copia.getConsultorioId(), copia.getId(), d.getId().tiempoComida(), d.getId().subgrupoId(), d.getEquivalentes()))
                .toList());
        List<MenuAlimento> menu = menus.buscarDelPlan(origen.getId());
        menus.saveAll(menu.stream()
                .map(m -> new MenuAlimento(
                        copia.getConsultorioId(), copia.getId(), m.getId().diaSemana(), m.getId().tiempoComida(), m.getId().alimentoId(), m.getEquivalentes()))
                .toList());
        menus.flush();
        bitacora.registrarAlConfirmar(
                AccionBitacora.CREAR_PLAN,
                ResultadoBitacora.EXITO,
                TenantContext.usuarioIdActual(),
                copia.getConsultorioId(),
                RECURSO,
                copia.getId());
        return copia;
    }

    private static String nombreDeLaCopia(PlanAlimentacion origen, String nombre) {
        if (nombre != null && !nombre.isBlank()) {
            return nombre.trim();
        }
        String base = origen.getNombre();
        int maximo = LARGO_MAXIMO_NOMBRE - SUFIJO_COPIA.length();
        return (base.length() > maximo ? base.substring(0, maximo) : base) + SUFIJO_COPIA;
    }
}
