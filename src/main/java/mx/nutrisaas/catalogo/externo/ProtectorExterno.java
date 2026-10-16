package mx.nutrisaas.catalogo.externo;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import java.time.Duration;
import java.util.function.Supplier;
import mx.nutrisaas.shared.exception.ServicioExternoNoDisponibleException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Protege las llamadas a una fuente: un limitador de tasa por debajo del límite oficial y un cortacircuitos.
 * El limitador va por fuera: una petición rechazada por el límite no cuenta como falla de la fuente.
 * Cualquier rechazo se convierte en {@link ServicioExternoNoDisponibleException} (503).
 */
public final class ProtectorExterno {

    private static final Logger log = LoggerFactory.getLogger(ProtectorExterno.class);
    private static final int VENTANA_DE_LLAMADAS = 10;
    private static final int LLAMADAS_MINIMAS = 5;
    private static final float PORCENTAJE_DE_FALLAS = 50;
    private static final Duration ESPERA_CON_CIRCUITO_ABIERTO = Duration.ofSeconds(30);

    private final String nombre;
    private final RateLimiter limitador;
    private final CircuitBreaker cortacircuitos;

    private ProtectorExterno(String nombre, RateLimiter limitador, CircuitBreaker cortacircuitos) {
        this.nombre = nombre;
        this.limitador = limitador;
        this.cortacircuitos = cortacircuitos;
    }

    /**
     * @param peticionesPorPeriodo peticiones permitidas en cada periodo
     * @param periodo duración del periodo
     */
    public static ProtectorExterno crear(String nombre, int peticionesPorPeriodo, Duration periodo) {
        RateLimiter limitador = RateLimiter.of(
                nombre,
                RateLimiterConfig.custom()
                        .limitForPeriod(peticionesPorPeriodo)
                        .limitRefreshPeriod(periodo)
                        .timeoutDuration(Duration.ZERO) // sin esperar: si no hay cupo, se responde 503 de inmediato
                        .build());
        CircuitBreaker cortacircuitos = CircuitBreaker.of(
                nombre,
                CircuitBreakerConfig.custom()
                        .slidingWindowSize(VENTANA_DE_LLAMADAS)
                        .minimumNumberOfCalls(LLAMADAS_MINIMAS)
                        .failureRateThreshold(PORCENTAJE_DE_FALLAS)
                        .waitDurationInOpenState(ESPERA_CON_CIRCUITO_ABIERTO)
                        .recordExceptions(ServicioExternoNoDisponibleException.class)
                        .build());
        return new ProtectorExterno(nombre, limitador, cortacircuitos);
    }

    /** Cierra el cortacircuitos y borra su historial de fallas (las pruebas comparten el adaptador entre casos). */
    public void reiniciar() {
        cortacircuitos.reset();
    }

    public <T> T ejecutar(Supplier<T> llamada) {
        try {
            return RateLimiter.decorateSupplier(limitador, CircuitBreaker.decorateSupplier(cortacircuitos, llamada))
                    .get();
        } catch (RequestNotPermitted ex) {
            log.warn("Límite de peticiones de {} alcanzado", nombre);
            throw new ServicioExternoNoDisponibleException(ex);
        } catch (CallNotPermittedException ex) {
            log.warn("Cortacircuitos de {} abierto: la fuente falló varias veces seguidas", nombre);
            throw new ServicioExternoNoDisponibleException(ex);
        }
    }
}
