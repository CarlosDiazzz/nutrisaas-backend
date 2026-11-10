package mx.nutrisaas.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import mx.nutrisaas.admin.runner.PrimerAdministradorRunner;
import mx.nutrisaas.admin.service.AdministradorService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

/** El primer administrador se crea solo si no hay ninguno y están las tres variables; nunca se registra la contraseña. */
class PrimerAdministradorRunnerTest {

    private static final String CONTRASENA = "una-contrasena-larga-1234";

    private final AdministradorService administradores = mock(AdministradorService.class);
    private final ListAppender<ILoggingEvent> registro = new ListAppender<>();
    private final Logger logger = (Logger) LoggerFactory.getLogger(PrimerAdministradorRunner.class);

    @BeforeEach
    void capturarElLog() {
        registro.start();
        logger.addAppender(registro);
    }

    @AfterEach
    void soltarElLog() {
        logger.detachAppender(registro);
    }

    private void ejecutar(String correo, String contrasena, String nombre) {
        new PrimerAdministradorRunner(administradores, correo, contrasena, nombre).run(null);
    }

    private String todoElLog() {
        return registro.list.stream().map(ILoggingEvent::getFormattedMessage).reduce("", (a, b) -> a + "\n" + b);
    }

    @Test
    void sinAdministradoresYConLasTresVariablesDeberiaCrearElPrimero() {
        when(administradores.existeAlguno()).thenReturn(false);

        ejecutar("Admin@NutriSaaS.mx", CONTRASENA, "Plataforma Admin");

        verify(administradores).crear("admin@nutrisaas.mx", CONTRASENA, "Plataforma", "Admin", null);
        assertThat(todoElLog()).contains("Se creó el primer administrador (admin@nutrisaas.mx)");
    }

    @Test
    void nuncaDeberiaEscribirLaContrasenaEnElLog() {
        when(administradores.existeAlguno()).thenReturn(false);

        ejecutar("admin@nutrisaas.mx", CONTRASENA, "Plataforma Admin");
        ejecutar("admin@nutrisaas.mx", "corta", "Plataforma Admin");
        ejecutar("", CONTRASENA, "Plataforma Admin");

        assertThat(todoElLog()).doesNotContain(CONTRASENA).doesNotContain("corta");
    }

    @Test
    void siYaHayUnAdministradorNoDeberiaHacerNada() {
        when(administradores.existeAlguno()).thenReturn(true);

        ejecutar("admin@nutrisaas.mx", CONTRASENA, "Plataforma Admin");

        verify(administradores, never()).crear(any(), any(), any(), any(), any());
    }

    @Test
    void conUnaVariableVaciaNoDeberiaCrearNadaYDeberiaAvisar() {
        when(administradores.existeAlguno()).thenReturn(false);

        ejecutar("", CONTRASENA, "Plataforma Admin");
        ejecutar("admin@nutrisaas.mx", "", "Plataforma Admin");
        ejecutar("admin@nutrisaas.mx", CONTRASENA, "  ");

        verify(administradores, never()).crear(any(), any(), any(), any(), any());
        assertThat(registro.list).hasSize(3).allSatisfy(e -> assertThat(e.getFormattedMessage()).contains("faltan"));
    }

    @Test
    void unaContrasenaDeMenosDeCatorceCaracteresNoDeberiaCrearNada() {
        when(administradores.existeAlguno()).thenReturn(false);

        ejecutar("admin@nutrisaas.mx", "1234567890123", "Plataforma Admin");

        verify(administradores, never()).crear(any(), any(), any(), any(), any());
        assertThat(todoElLog()).contains("al menos 14 caracteres");
    }

    @Test
    void conCatorceCaracteresExactosSiDeberiaCrearlo() {
        when(administradores.existeAlguno()).thenReturn(false);

        ejecutar("admin@nutrisaas.mx", "12345678901234", "Plataforma Admin");

        verify(administradores).crear("admin@nutrisaas.mx", "12345678901234", "Plataforma", "Admin", null);
    }

    @Test
    void conUnSoloNombreDeberiaCompletarElApellido() {
        when(administradores.existeAlguno()).thenReturn(false);

        ejecutar("admin@nutrisaas.mx", CONTRASENA, "Plataforma");

        verify(administradores).crear("admin@nutrisaas.mx", CONTRASENA, "Plataforma", "Administrador", null);
    }

    @Test
    void unNombreLargoDeberiaDejarElRestoComoApellido() {
        when(administradores.existeAlguno()).thenReturn(false);

        ejecutar("admin@nutrisaas.mx", CONTRASENA, "Ana María López Ruiz");

        verify(administradores).crear("admin@nutrisaas.mx", CONTRASENA, "Ana", "María López Ruiz", null);
    }
}
