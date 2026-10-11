package mx.nutrisaas.auth.controller;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** Cookie del token de renovación: httpOnly, SameSite=Strict y limitada a {@code /api/auth}. */
@Component
public class CookieTokenRenovacion {

    public static final String NOMBRE = "refresh_token";
    private static final String RUTA = "/api/auth";

    private final boolean segura;
    private final Duration vigencia;

    public CookieTokenRenovacion(
            @Value("${nutrisaas.auth.cookie-segura}") boolean segura,
            @Value("${nutrisaas.auth.renovacion-dias}") long diasDeVigencia) {
        this.segura = segura;
        this.vigencia = Duration.ofDays(diasDeVigencia);
    }

    public ResponseCookie crear(String token) {
        return construir(token, vigencia);
    }

    public ResponseCookie borrar() {
        return construir("", Duration.ZERO);
    }

    private ResponseCookie construir(String valor, Duration duracion) {
        return ResponseCookie.from(NOMBRE, valor)
                .httpOnly(true)
                .secure(segura)
                .sameSite("Strict")
                .path(RUTA)
                .maxAge(duracion)
                .build();
    }
}
