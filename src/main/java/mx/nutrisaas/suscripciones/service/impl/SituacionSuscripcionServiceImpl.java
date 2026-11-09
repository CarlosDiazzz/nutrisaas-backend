package mx.nutrisaas.suscripciones.service.impl;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import mx.nutrisaas.consultorio.domain.Consultorio;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.suscripciones.domain.CalculadoraSituacion;
import mx.nutrisaas.suscripciones.domain.EstadoSuscripcion;
import mx.nutrisaas.suscripciones.repository.SuscripcionRepository;
import mx.nutrisaas.suscripciones.service.SituacionSuscripcionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class SituacionSuscripcionServiceImpl implements SituacionSuscripcionService {

    private static final long MAXIMO_DE_CONSULTORIOS_EN_CACHE = 10_000;

    private final SuscripcionRepository suscripciones;
    private final ConsultorioService consultorios;
    private final Clock reloj;
    private final Cache<Long, EstadoSuscripcion> cache;

    @Autowired
    public SituacionSuscripcionServiceImpl(
            SuscripcionRepository suscripciones,
            ConsultorioService consultorios,
            Clock reloj,
            @Value("${nutrisaas.suscripcion.cache-segundos}") long segundosEnCache) {
        this(suscripciones, consultorios, reloj, segundosEnCache, Ticker.systemTicker());
    }

    /** El {@code Ticker} permite avanzar el tiempo de la caché en las pruebas. */
    SituacionSuscripcionServiceImpl(
            SuscripcionRepository suscripciones,
            ConsultorioService consultorios,
            Clock reloj,
            long segundosEnCache,
            Ticker ticker) {
        this.suscripciones = suscripciones;
        this.consultorios = consultorios;
        this.reloj = reloj;
        // Con 0 segundos no se guarda nada (las pruebas necesitan ver cada cambio de inmediato).
        this.cache = segundosEnCache <= 0
                ? null
                : Caffeine.newBuilder()
                        .ticker(ticker)
                        .expireAfterWrite(Duration.ofSeconds(segundosEnCache))
                        .maximumSize(MAXIMO_DE_CONSULTORIOS_EN_CACHE)
                        .build();
    }

    @Override
    @Transactional(readOnly = true)
    public EstadoSuscripcion obtener(Long consultorioId) {
        return cache == null ? calcular(consultorioId) : cache.get(consultorioId, this::calcular);
    }

    @Override
    public void invalidar(Long consultorioId) {
        if (cache == null) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int estado) {
                    cache.invalidate(consultorioId);
                }
            });
        } else {
            cache.invalidate(consultorioId);
        }
    }

    private EstadoSuscripcion calcular(Long consultorioId) {
        Consultorio consultorio = consultorios.obtener(consultorioId);
        LocalDate hoy = LocalDate.now(reloj.withZone(ZoneId.of(consultorio.getZonaHoraria())));
        return CalculadoraSituacion.calcular(
                consultorioId,
                consultorio.getEstado(),
                suscripciones.findByConsultorioIdAndCanceladaEnIsNullOrderByFechaInicioAsc(consultorioId),
                hoy);
    }
}
