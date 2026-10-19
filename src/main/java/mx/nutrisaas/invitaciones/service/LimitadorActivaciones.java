package mx.nutrisaas.invitaciones.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import java.time.Duration;
import mx.nutrisaas.shared.exception.DemasiadasPeticionesException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Limita las activaciones fallidas por dirección IP (en memoria, por instancia). Solo los fallos consumen
 * cupo: una activación correcta no cuenta, y con el cupo agotado ni siquiera se prueba el código.
 */
@Component
public class LimitadorActivaciones {

    static final String MENSAJE_LIMITE = "Demasiados intentos. Espera unos minutos e inténtalo de nuevo.";

    private final int maximoFallos;
    private final Duration ventana;
    private final Cache<String, RateLimiter> porIp;

    public LimitadorActivaciones(
            @Value("${nutrisaas.invitaciones.max-fallos-por-ip}") int maximoFallos,
            @Value("${nutrisaas.invitaciones.minutos-de-ventana}") long minutosDeVentana) {
        this.maximoFallos = maximoFallos;
        this.ventana = Duration.ofMinutes(minutosDeVentana);
        this.porIp = Caffeine.newBuilder().expireAfterAccess(ventana).build();
    }

    /** @throws DemasiadasPeticionesException si la IP ya agotó sus intentos fallidos de la ventana */
    public void verificarDisponible(String ip) {
        if (limitadorDe(ip).getMetrics().getAvailablePermissions() <= 0) {
            throw new DemasiadasPeticionesException(MENSAJE_LIMITE);
        }
    }

    public void registrarFallo(String ip) {
        limitadorDe(ip).acquirePermission();
    }

    private RateLimiter limitadorDe(String ip) {
        return porIp.get(ip, clave -> RateLimiter.of(
                "activaciones-" + clave,
                RateLimiterConfig.custom()
                        .limitForPeriod(maximoFallos)
                        .limitRefreshPeriod(ventana)
                        .timeoutDuration(Duration.ZERO)
                        .build()));
    }
}
