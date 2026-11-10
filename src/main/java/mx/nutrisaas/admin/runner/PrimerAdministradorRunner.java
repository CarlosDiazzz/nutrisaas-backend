package mx.nutrisaas.admin.runner;

import mx.nutrisaas.admin.service.AdministradorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Crea el primer administrador al arrancar, solo si no existe ninguno y están definidas
 * {@code NUTRISAAS_ADMIN_EMAIL}, {@code NUTRISAAS_ADMIN_PASSWORD} y {@code NUTRISAAS_ADMIN_NOMBRE}. Es idempotente y
 * nunca escribe la contraseña en el log. No hay registro público de administradores.
 */
@Component
public class PrimerAdministradorRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PrimerAdministradorRunner.class);
    private static final String APELLIDO_SI_FALTA = "Administrador";

    private final AdministradorService administradores;
    private final String email;
    private final String contrasena;
    private final String nombreCompleto;

    public PrimerAdministradorRunner(
            AdministradorService administradores,
            @Value("${nutrisaas.admin.email:}") String email,
            @Value("${nutrisaas.admin.password:}") String contrasena,
            @Value("${nutrisaas.admin.nombre:}") String nombreCompleto) {
        this.administradores = administradores;
        this.email = email.trim().toLowerCase();
        this.contrasena = contrasena;
        this.nombreCompleto = nombreCompleto.trim();
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        if (administradores.existeAlguno()) {
            return;
        }
        if (email.isEmpty() || contrasena.isEmpty() || nombreCompleto.isEmpty()) {
            log.warn("No hay administradores y faltan NUTRISAAS_ADMIN_EMAIL, NUTRISAAS_ADMIN_PASSWORD o NUTRISAAS_ADMIN_NOMBRE: no se creó ninguno.");
            return;
        }
        if (contrasena.length() < AdministradorService.LONGITUD_MINIMA_CONTRASENA) {
            log.error("NUTRISAAS_ADMIN_PASSWORD debe tener al menos {} caracteres: no se creó el administrador.",
                    AdministradorService.LONGITUD_MINIMA_CONTRASENA);
            return;
        }
        // «Plataforma Admin» → nombre «Plataforma», primer apellido «Admin»; con una sola palabra se completa el apellido.
        String[] partes = nombreCompleto.split("\\s+", 2);
        String apellido = partes.length > 1 ? partes[1] : APELLIDO_SI_FALTA;
        administradores.crear(email, contrasena, partes[0], apellido, null);
        log.info("Se creó el primer administrador ({}).", email);
    }
}
