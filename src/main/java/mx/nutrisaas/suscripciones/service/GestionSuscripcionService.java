package mx.nutrisaas.suscripciones.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import mx.nutrisaas.suscripciones.domain.MetodoPago;
import mx.nutrisaas.suscripciones.domain.PagoSuscripcion;
import mx.nutrisaas.suscripciones.domain.PlanSuscripcion;
import mx.nutrisaas.suscripciones.domain.Suscripcion;

/** Lo que el administrador de la plataforma hace con los periodos, los pagos y el catálogo de planes. */
public interface GestionSuscripcionService {

    /** Datos de un pago. El monto lo propone la interfaz (precio × meses) y el administrador puede cambiarlo. */
    record RegistroPago(
            Short planId,
            int meses,
            BigDecimal monto,
            MetodoPago metodo,
            String referencia,
            LocalDate pagadoEl,
            String notas) {}

    /** Un periodo con su pago; {@code pago} es nulo en la prueba y en un periodo creado por un cambio de plan. */
    record PeriodoConPago(Suscripcion periodo, PagoSuscripcion pago) {}

    /**
     * Crea, en una transacción, el periodo que empieza en {@code max(hoy, fin del último periodo no cancelado)} y dura
     * {@code meses}, con el plan y el precio del catálogo <b>en ese momento</b> (precio pactado), y el pago ligado a él.
     * Si el consultorio estaba vencido, el periodo empieza hoy y la escritura se habilita de inmediato.
     */
    PeriodoConPago registrarPago(Long consultorioId, RegistroPago pago, Long administradorId);

    /**
     * Cambio de plan inmediato y sin prorrateo: cancela el periodo vigente y crea {@code [hoy, fin anterior)} con el plan
     * nuevo, su precio y el mismo {@code es_prueba}.
     *
     * @param pacientesActivos pacientes activos del consultorio, para no pasar a un plan menor que su uso
     * @throws mx.nutrisaas.suscripciones.domain.LimitePacientesException si el plan nuevo es menor que el uso
     */
    Suscripcion cambiarPlan(Long consultorioId, Short planId, long pacientesActivos);

    /** Todos los periodos del consultorio, también los cancelados, del más reciente al más antiguo. */
    List<PeriodoConPago> historial(Long consultorioId);

    /** Periodos no cancelados de cada consultorio (los consultorios sin periodos no aparecen). */
    Map<Long, List<Suscripcion>> periodosDe(Collection<Long> consultorioIds);

    /** Todos los planes, activos o no. */
    List<PlanSuscripcion> listarPlanes();

    PlanSuscripcion crearPlan(String nombre, BigDecimal precioMensual, Integer maxPacientes, Integer maxNutriologos);

    /**
     * Edita un plan. Cambiar el precio <b>no</b> afecta a los periodos ya creados. No se puede desactivar el último plan
     * activo ni renombrar el plan de la prueba gratuita.
     */
    PlanSuscripcion editarPlan(
            Short id, String nombre, BigDecimal precioMensual, Integer maxPacientes, Integer maxNutriologos, boolean activo);
}
