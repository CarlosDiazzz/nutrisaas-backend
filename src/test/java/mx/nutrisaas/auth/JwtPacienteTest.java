package mx.nutrisaas.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import mx.nutrisaas.auth.security.JwtService;
import mx.nutrisaas.shared.exception.AccesoDenegadoException;
import mx.nutrisaas.shared.tenant.TenantContext;
import mx.nutrisaas.shared.tenant.UsuarioAutenticado;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class JwtPacienteTest {

    private static final String SECRETO = "secreto-de-prueba-con-longitud-suficiente-0123456789";
    private static final UsuarioAutenticado PACIENTE = new UsuarioAutenticado(21L, "PACIENTE", 3L, "Ana", 15L);

    private final JwtService servicio =
            new JwtService(SECRETO, 15, Clock.fixed(Instant.parse("2027-03-15T16:00:00Z"), ZoneOffset.UTC));

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private void autenticar(UsuarioAutenticado usuario) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(usuario, null, List.of()));
    }

    @Test
    void deberiaLlevarElPacienteIdEnElTokenDeUnPaciente() {
        assertThat(servicio.validar(servicio.generar(PACIENTE))).contains(PACIENTE);
    }

    @Test
    void elPacienteIdDeLaPeticionDeberiaSalirDelUsuarioAutenticado() {
        autenticar(PACIENTE);

        assertThat(TenantContext.pacienteIdActual()).isEqualTo(15L);
    }

    @Test
    void unaCuentaQueNoEsDePacienteNoDeberiaTenerPacienteId() {
        autenticar(new UsuarioAutenticado(7L, "NUTRIOLOGO", 3L, "Laura"));

        assertThatThrownBy(TenantContext::pacienteIdActual).isInstanceOf(AccesoDenegadoException.class);
    }
}
