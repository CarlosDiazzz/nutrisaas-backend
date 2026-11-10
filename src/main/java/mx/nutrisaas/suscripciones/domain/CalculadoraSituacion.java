package mx.nutrisaas.suscripciones.domain;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mx.nutrisaas.consultorio.domain.EstadoConsultorio;

/**
 * Reglas de la situación de un consultorio (CONTEXTO_SPRINT4, «Suscripción del consultorio»). Dominio puro: recibe
 * los periodos y el día, y no depende de Spring ni de la base de datos.
 */
public final class CalculadoraSituacion {

    /** Días antes de vencer a partir de los cuales la suscripción se considera «por vencer». */
    public static final int DIAS_POR_VENCER = 7;

    private CalculadoraSituacion() {}

    /**
     * @param periodos periodos no cancelados del consultorio
     * @param hoy el día en la zona horaria del consultorio
     */
    public static EstadoSuscripcion calcular(
            Long consultorioId, EstadoConsultorio estado, List<Suscripcion> periodos, LocalDate hoy) {
        Optional<Suscripcion> vigente = periodos.stream().filter(p -> p.rigeEl(hoy)).findFirst();
        Optional<Suscripcion> referencia =
                vigente.or(() -> periodos.stream().max(Comparator.comparing(Suscripcion::getFechaFin)));

        LocalDate finDeLaCadena = vigente.map(p -> ultimoDiaSinServicio(p, periodos)).orElse(null);
        long diasRestantes = finDeLaCadena == null ? 0 : ChronoUnit.DAYS.between(hoy, finDeLaCadena);
        LocalDate vence = finDeLaCadena != null
                ? finDeLaCadena.minusDays(1)
                : referencia.map(Suscripcion::vence).orElse(null);

        return new EstadoSuscripcion(
                consultorioId,
                situacion(estado, vigente, diasRestantes),
                referencia.map(p -> p.getPlan().getId()).orElse(null),
                referencia.map(p -> p.getPlan().getNombre()).orElse(null),
                referencia.map(p -> p.getPlan().getPrecioMensual()).orElse(null),
                referencia.map(p -> p.getPlan().getMaxPacientes()).orElse(null),
                referencia.map(p -> p.getPlan().getMaxNutriologos()).orElse(null),
                vigente.map(Suscripcion::esPrueba).orElse(false),
                vigente.map(Suscripcion::getPrecioMensual).orElse(null),
                vigente.map(Suscripcion::getFechaInicio).orElse(null),
                vigente.map(Suscripcion::vence).orElse(null),
                vence,
                diasRestantes,
                hoy);
    }

    private static SituacionSuscripcion situacion(EstadoConsultorio estado, Optional<Suscripcion> vigente, long dias) {
        if (estado == EstadoConsultorio.SUSPENDIDO) {
            return SituacionSuscripcion.SUSPENDIDO;
        }
        if (vigente.isEmpty()) {
            return SituacionSuscripcion.VENCIDA;
        }
        boolean porVencer = dias <= DIAS_POR_VENCER;
        if (vigente.get().esPrueba()) {
            return porVencer ? SituacionSuscripcion.PRUEBA_POR_VENCER : SituacionSuscripcion.PRUEBA;
        }
        return porVencer ? SituacionSuscripcion.POR_VENCER : SituacionSuscripcion.AL_CORRIENTE;
    }

    /**
     * Sigue los periodos que empiezan justo donde termina el anterior: un periodo futuro ya pagado y contiguo
     * hace que el consultorio no esté por vencer.
     */
    private static LocalDate ultimoDiaSinServicio(Suscripcion vigente, List<Suscripcion> periodos) {
        LocalDate fin = vigente.getFechaFin();
        Optional<Suscripcion> siguiente = contiguoA(fin, periodos);
        while (siguiente.isPresent()) {
            fin = siguiente.get().getFechaFin();
            siguiente = contiguoA(fin, periodos);
        }
        return fin;
    }

    private static Optional<Suscripcion> contiguoA(LocalDate fin, List<Suscripcion> periodos) {
        return periodos.stream().filter(p -> p.getFechaInicio().equals(fin)).findFirst();
    }
}
