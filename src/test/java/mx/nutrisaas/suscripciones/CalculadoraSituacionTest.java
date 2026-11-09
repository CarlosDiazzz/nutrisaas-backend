package mx.nutrisaas.suscripciones;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import mx.nutrisaas.consultorio.domain.EstadoConsultorio;
import mx.nutrisaas.suscripciones.domain.CalculadoraSituacion;
import mx.nutrisaas.suscripciones.domain.EstadoSuscripcion;
import mx.nutrisaas.suscripciones.domain.PlanSuscripcion;
import mx.nutrisaas.suscripciones.domain.SituacionSuscripcion;
import mx.nutrisaas.suscripciones.domain.Suscripcion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Con «hoy» = 08/11/2026 (los consultorios de la tabla de valores de prueba del Sprint 4). */
class CalculadoraSituacionTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 8);
    private static final Long CONSULTORIO = 1L;
    private static final PlanSuscripcion BASICO = new PlanSuscripcion("Básico", new BigDecimal("299.00"), 30, 1);
    private static final PlanSuscripcion PROFESIONAL = new PlanSuscripcion("Profesional", new BigDecimal("499.00"), 150, 3);
    private static final PlanSuscripcion CLINICA = new PlanSuscripcion("Clínica", new BigDecimal("899.00"), null, null);

    private static LocalDate dia(String fecha) {
        return LocalDate.parse("2026-" + fecha);
    }

    private static Suscripcion pagado(PlanSuscripcion plan, String inicio, String fin) {
        return Suscripcion.pagada(CONSULTORIO, plan, plan.getPrecioMensual(), dia(inicio), dia(fin));
    }

    private static Suscripcion prueba(String inicio, String fin) {
        LocalDate desde = dia(inicio);
        return Suscripcion.prueba(CONSULTORIO, PROFESIONAL, desde, (int) java.time.temporal.ChronoUnit.DAYS.between(desde, dia(fin)));
    }

    private static EstadoSuscripcion calcular(EstadoConsultorio estado, LocalDate hoy, Suscripcion... periodos) {
        return CalculadoraSituacion.calcular(CONSULTORIO, estado, List.of(periodos), hoy);
    }

    private static EstadoSuscripcion calcular(Suscripcion... periodos) {
        return calcular(EstadoConsultorio.ACTIVO, HOY, periodos);
    }

    @Test
    void nutriSaludDeberiaEstarAlCorrienteYVencerEl30DeNoviembre() {
        EstadoSuscripcion estado = calcular(
                prueba("09-01", "10-01"), pagado(PROFESIONAL, "10-01", "11-01"), pagado(PROFESIONAL, "11-01", "12-01"));

        assertThat(estado.situacion()).isEqualTo(SituacionSuscripcion.AL_CORRIENTE);
        assertThat(estado.vence()).isEqualTo(dia("11-30"));
        assertThat(estado.inicio()).isEqualTo(dia("11-01"));
        assertThat(estado.diasRestantes()).isEqualTo(23);
        assertThat(estado.esPrueba()).isFalse();
        assertThat(estado.planNombre()).isEqualTo("Profesional");
        assertThat(estado.maxPacientes()).isEqualTo(150);
    }

    @Test
    void mitlaConPruebaQueTerminaEl12DeberiaEstarPruebaPorVencer() {
        EstadoSuscripcion estado = calcular(prueba("10-13", "11-13"));

        assertThat(estado.situacion()).isEqualTo(SituacionSuscripcion.PRUEBA_POR_VENCER);
        assertThat(estado.vence()).isEqualTo(dia("11-12"));
        assertThat(estado.esPrueba()).isTrue();
    }

    @Test
    void vidaSanaQueVenceEl14DeberiaEstarPorVencerConSieteDias() {
        EstadoSuscripcion estado = calcular(pagado(BASICO, "10-15", "11-15"));

        assertThat(estado.situacion()).isEqualTo(SituacionSuscripcion.POR_VENCER);
        assertThat(estado.vence()).isEqualTo(dia("11-14"));
        assertThat(estado.diasRestantes()).isEqualTo(7);
        assertThat(estado.maxPacientes()).isEqualTo(30);
    }

    @Test
    void clinicaQueVenceEl5DeDiciembreDeberiaEstarAlCorrienteSinLimiteDePacientes() {
        EstadoSuscripcion estado = calcular(pagado(CLINICA, "11-06", "12-06"));

        assertThat(estado.situacion()).isEqualTo(SituacionSuscripcion.AL_CORRIENTE);
        assertThat(estado.vence()).isEqualTo(dia("12-05"));
        assertThat(estado.maxPacientes()).isNull();
        assertThat(estado.maxNutriologos()).isNull();
    }

    @Test
    void nutriFitConElPeriodoTerminadoEl31DeOctubreDeberiaEstarVencida() {
        EstadoSuscripcion estado = calcular(pagado(PROFESIONAL, "10-01", "11-01"));

        assertThat(estado.situacion()).isEqualTo(SituacionSuscripcion.VENCIDA);
        assertThat(estado.situacion().esSoloLectura()).isTrue();
        assertThat(estado.vence()).isEqualTo(dia("10-31"));
        assertThat(estado.inicio()).isNull();
        assertThat(estado.diasRestantes()).isZero();
        assertThat(estado.planNombre()).as("el último plan que tuvo").isEqualTo("Profesional");
    }

    @Test
    void unConsultorioSuspendidoDeberiaEstarSuspendidoAunqueTengaUnPeriodoVigente() {
        EstadoSuscripcion estado = calcular(EstadoConsultorio.SUSPENDIDO, HOY, pagado(BASICO, "11-01", "12-01"));

        assertThat(estado.situacion()).isEqualTo(SituacionSuscripcion.SUSPENDIDO);
        assertThat(estado.situacion().esSoloLectura()).isFalse();
        assertThat(estado.planNombre()).isEqualTo("Básico");
    }

    @Test
    void unaPruebaConMasDeSieteDiasDeberiaEstarSoloEnPrueba() {
        EstadoSuscripcion estado = calcular(prueba("11-01", "12-01"));

        assertThat(estado.situacion()).isEqualTo(SituacionSuscripcion.PRUEBA);
        assertThat(estado.diasRestantes()).isEqualTo(23);
    }

    @ParameterizedTest(name = "faltan {0} días → {1}")
    @CsvSource({"8,AL_CORRIENTE", "7,POR_VENCER", "2,POR_VENCER", "1,POR_VENCER"})
    void elLimiteDeLosSieteDiasCuentaDesdeElPrimerDiaSinServicio(int dias, SituacionSuscripcion esperada) {
        LocalDate fin = HOY.plusDays(dias);
        EstadoSuscripcion estado = calcular(
                Suscripcion.pagada(CONSULTORIO, PROFESIONAL, new BigDecimal("499"), HOY.minusDays(20), fin));

        assertThat(estado.situacion()).isEqualTo(esperada);
        assertThat(estado.diasRestantes()).isEqualTo(dias);
        assertThat(estado.vence()).isEqualTo(fin.minusDays(1));
    }

    @Test
    void elDiaEnQueTerminaElPeriodoYaNoHayServicioPorqueLaFechaFinEsExclusiva() {
        Suscripcion periodo = pagado(PROFESIONAL, "10-08", "11-08");

        assertThat(calcular(EstadoConsultorio.ACTIVO, dia("11-07"), periodo).situacion())
                .as("el último día con servicio")
                .isEqualTo(SituacionSuscripcion.POR_VENCER);
        assertThat(calcular(EstadoConsultorio.ACTIVO, dia("11-08"), periodo).situacion())
                .as("el primer día sin servicio")
                .isEqualTo(SituacionSuscripcion.VENCIDA);
    }

    @Test
    void unPeriodoFuturoPagadoYContiguoHaceQueNoEsteNiPorVencerNiVenza() {
        EstadoSuscripcion estado = calcular(pagado(BASICO, "10-15", "11-15"), pagado(BASICO, "11-15", "12-15"));

        assertThat(estado.situacion()).isEqualTo(SituacionSuscripcion.AL_CORRIENTE);
        assertThat(estado.vence()).isEqualTo(dia("12-14"));
        assertThat(estado.diasRestantes()).isEqualTo(37);
        assertThat(estado.inicio()).as("el periodo vigente sigue siendo el primero").isEqualTo(dia("10-15"));
    }

    @Test
    void unaPruebaSeguidaDeUnPeriodoPagadoSeSigueMostrandoComoPrueba() {
        EstadoSuscripcion estado = calcular(prueba("10-13", "11-13"), pagado(PROFESIONAL, "11-13", "12-13"));

        assertThat(estado.situacion()).isEqualTo(SituacionSuscripcion.PRUEBA);
        assertThat(estado.vence()).isEqualTo(dia("12-12"));
    }

    @Test
    void unPeriodoFuturoConHuecoNoEvitaQueElVigenteVenza() {
        EstadoSuscripcion estado = calcular(pagado(BASICO, "10-15", "11-15"), pagado(BASICO, "11-20", "12-20"));

        assertThat(estado.situacion()).isEqualTo(SituacionSuscripcion.POR_VENCER);
        assertThat(estado.vence()).isEqualTo(dia("11-14"));
    }

    @Test
    void unPeriodoCanceladoNoCuenta() {
        Suscripcion anterior = pagado(PROFESIONAL, "11-01", "12-01");
        anterior.cancelar(Instant.parse("2026-11-08T16:00:00Z"));

        EstadoSuscripcion estado = calcular(anterior);

        assertThat(estado.situacion()).isEqualTo(SituacionSuscripcion.VENCIDA);
    }

    @Test
    void sinPeriodosDeberiaEstarVencidaSinPlanNiFecha() {
        EstadoSuscripcion estado = calcular();

        assertThat(estado.situacion()).isEqualTo(SituacionSuscripcion.VENCIDA);
        assertThat(estado.tienePlan()).isFalse();
        assertThat(estado.vence()).isNull();
        assertThat(estado.inicio()).isNull();
    }

    @Test
    void unPeriodoQueTodaviaNoEmpiezaNoLeDaServicio() {
        EstadoSuscripcion estado = calcular(pagado(PROFESIONAL, "11-09", "12-09"));

        assertThat(estado.situacion()).isEqualTo(SituacionSuscripcion.VENCIDA);
    }

    @Test
    void laPruebaGratuitaDelPlanProfesionalDuraLosDiasIndicadosYNoCuesta() {
        Suscripcion prueba = Suscripcion.prueba(CONSULTORIO, PROFESIONAL, HOY, 30);

        assertThat(prueba.getFechaInicio()).isEqualTo(dia("11-08"));
        assertThat(prueba.getFechaFin()).isEqualTo(dia("12-08"));
        assertThat(prueba.vence()).isEqualTo(dia("12-07"));
        assertThat(prueba.getPrecioMensual()).isEqualByComparingTo("0");
        assertThat(prueba.esPrueba()).isTrue();
    }
}
