package mx.nutrisaas.support;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Reloj de pruebas que se puede mover: las pruebas de avisos recorren varios días en un mismo contexto. */
public class RelojAjustable extends Clock {

    private volatile Instant ahora;
    private final ZoneId zona;

    public RelojAjustable(Instant ahora) {
        this(ahora, ZoneOffset.UTC);
    }

    private RelojAjustable(Instant ahora, ZoneId zona) {
        this.ahora = ahora;
        this.zona = zona;
    }

    public void fijar(Instant nuevo) {
        this.ahora = nuevo;
    }

    @Override
    public ZoneId getZone() {
        return zona;
    }

    @Override
    public Clock withZone(ZoneId otraZona) {
        RelojAjustable origen = this;
        // Una vista con otra zona que sigue el mismo instante: los servicios piden «hoy» en la zona de cada consultorio.
        return new Clock() {
            @Override
            public ZoneId getZone() {
                return otraZona;
            }

            @Override
            public Clock withZone(ZoneId zona) {
                return origen.withZone(zona);
            }

            @Override
            public Instant instant() {
                return origen.instant();
            }
        };
    }

    @Override
    public Instant instant() {
        return ahora;
    }
}
