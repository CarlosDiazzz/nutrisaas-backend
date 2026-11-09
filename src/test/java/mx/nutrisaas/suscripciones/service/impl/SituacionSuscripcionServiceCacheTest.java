package mx.nutrisaas.suscripciones.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import mx.nutrisaas.consultorio.domain.Consultorio;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.suscripciones.domain.SituacionSuscripcion;
import mx.nutrisaas.suscripciones.repository.SuscripcionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** La situación se guarda 60 s por consultorio y se olvida al invalidarla. */
class SituacionSuscripcionServiceCacheTest {

    private static final Long CONSULTORIO = 7L;

    private final SuscripcionRepository suscripciones = mock(SuscripcionRepository.class);
    private final ConsultorioService consultorios = mock(ConsultorioService.class);
    private final AtomicLong nanosegundos = new AtomicLong();
    private final Ticker ticker = nanosegundos::get;
    private final Clock reloj = Clock.fixed(Instant.parse("2026-11-08T16:00:00Z"), ZoneOffset.UTC);

    @BeforeEach
    void consultorioSinPeriodos() {
        when(consultorios.obtener(anyLong())).thenReturn(new Consultorio("Consultorio de prueba"));
        when(suscripciones.findByConsultorioIdAndCanceladaEnIsNullOrderByFechaInicioAsc(anyLong())).thenReturn(List.of());
    }

    private SituacionSuscripcionServiceImpl servicio(long segundos) {
        return new SituacionSuscripcionServiceImpl(suscripciones, consultorios, reloj, segundos, ticker);
    }

    private void avanzar(long segundos) {
        nanosegundos.addAndGet(Duration.ofSeconds(segundos).toNanos());
    }

    private void consultasALaBase(int veces) {
        verify(suscripciones, times(veces)).findByConsultorioIdAndCanceladaEnIsNullOrderByFechaInicioAsc(CONSULTORIO);
    }

    @Test
    void dosConsultasDentroDeLos60SegundosDeberianLeerLaBaseUnaSolaVez() {
        SituacionSuscripcionServiceImpl servicio = servicio(60);

        assertThat(servicio.obtener(CONSULTORIO).situacion()).isEqualTo(SituacionSuscripcion.VENCIDA);
        avanzar(59);
        servicio.obtener(CONSULTORIO);

        consultasALaBase(1);
    }

    @Test
    void despuesDe60SegundosDeberiaVolverALeerLaBase() {
        SituacionSuscripcionServiceImpl servicio = servicio(60);

        servicio.obtener(CONSULTORIO);
        avanzar(61);
        servicio.obtener(CONSULTORIO);

        consultasALaBase(2);
    }

    @Test
    void invalidarDeberiaOlvidarElEstadoDeEseConsultorio() {
        SituacionSuscripcionServiceImpl servicio = servicio(60);
        servicio.obtener(CONSULTORIO);

        servicio.invalidar(CONSULTORIO);
        servicio.obtener(CONSULTORIO);

        consultasALaBase(2);
    }

    @Test
    void cadaConsultorioTieneSuPropiaEntradaEnLaCache() {
        SituacionSuscripcionServiceImpl servicio = servicio(60);

        servicio.obtener(CONSULTORIO);
        servicio.obtener(8L);
        servicio.obtener(CONSULTORIO);

        consultasALaBase(1);
        verify(suscripciones, times(1)).findByConsultorioIdAndCanceladaEnIsNullOrderByFechaInicioAsc(8L);
    }

    @Test
    void conCeroSegundosNoDeberiaGuardarNada() {
        SituacionSuscripcionServiceImpl servicio = servicio(0);

        servicio.obtener(CONSULTORIO);
        servicio.obtener(CONSULTORIO);
        servicio.invalidar(CONSULTORIO);

        consultasALaBase(2);
    }
}
