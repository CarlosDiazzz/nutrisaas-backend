package mx.nutrisaas.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.jsonwebtoken.security.WeakKeyException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import mx.nutrisaas.auth.security.JwtService;
import mx.nutrisaas.shared.tenant.UsuarioAutenticado;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRETO = "secreto-de-prueba-con-longitud-suficiente-0123456789";
    private static final Instant AHORA = Instant.parse("2027-02-15T16:00:00Z");
    private static final UsuarioAutenticado USUARIO = new UsuarioAutenticado(7L, "NUTRIOLOGO", 3L, "Laura");

    private final JwtService servicio = new JwtService(SECRETO, 15, Clock.fixed(AHORA, ZoneOffset.UTC));

    @Test
    void deberiaRecuperarLosClaimsDelUsuarioDeUnTokenValido() {
        String token = servicio.generar(USUARIO);

        assertThat(servicio.validar(token)).contains(USUARIO);
    }

    @Test
    void deberiaRechazarUnTokenExpirado() {
        String token = servicio.generar(USUARIO);
        JwtService despues = new JwtService(SECRETO, 15, Clock.fixed(AHORA.plusSeconds(15 * 60 + 1), ZoneOffset.UTC));

        assertThat(despues.validar(token)).isEmpty();
    }

    @Test
    void deberiaAceptarUnTokenJustoAntesDeExpirar() {
        String token = servicio.generar(USUARIO);
        JwtService casiExpirado = new JwtService(SECRETO, 15, Clock.fixed(AHORA.plusSeconds(15 * 60 - 1), ZoneOffset.UTC));

        assertThat(casiExpirado.validar(token)).isPresent();
    }

    @Test
    void deberiaRechazarUnTokenFirmadoConOtroSecreto() {
        String token = new JwtService("otro-secreto-distinto-con-longitud-suficiente-9876", 15, Clock.fixed(AHORA, ZoneOffset.UTC))
                .generar(USUARIO);

        assertThat(servicio.validar(token)).isEmpty();
    }

    @Test
    void deberiaRechazarUnTokenManipulado() {
        String token = servicio.generar(USUARIO);
        String[] partes = token.split("\\.");
        String manipulado = partes[0] + "." + partes[1].substring(0, partes[1].length() - 2) + "AA." + partes[2];

        assertThat(servicio.validar(manipulado)).isEmpty();
    }

    @Test
    void deberiaRechazarTextoQueNoEsUnToken() {
        assertThat(servicio.validar("no-es-un-jwt")).isEmpty();
    }

    @Test
    void deberiaPermitirUsuariosSinConsultorio() {
        UsuarioAutenticado admin = new UsuarioAutenticado(1L, "ADMIN", null, "Root");

        assertThat(servicio.validar(servicio.generar(admin))).contains(admin);
    }

    @Test
    void deberiaNegarseAArrancarConUnSecretoCorto() {
        assertThatThrownBy(() -> new JwtService("corto", 15, Clock.systemUTC())).isInstanceOf(WeakKeyException.class);
    }
}
