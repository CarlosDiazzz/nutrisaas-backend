package mx.nutrisaas.invitaciones.service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import mx.nutrisaas.shared.correo.MensajeCorreo;
import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

/** Arma el correo de invitación. El vencimiento se muestra en la zona horaria del consultorio, en español. */
@Component
public class PlantillaInvitacion {

    private static final String PLANTILLA = "correo/invitacion-paciente";
    private static final String ASUNTO = "Te invitaron a usar la aplicación de NutriSaaS";
    private static final Locale ESPANOL_MEXICO = Locale.forLanguageTag("es-MX");
    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", ESPANOL_MEXICO);

    private final TemplateEngine motor;

    public PlantillaInvitacion(TemplateEngine motor) {
        this.motor = motor;
    }

    /** Los datos que cambian de una invitación a otra. */
    public record Datos(
            String destinatario,
            String paciente,
            String nutriologo,
            String consultorio,
            ZoneId zonaHoraria,
            String codigo,
            Instant venceEn) {}

    public MensajeCorreo armar(Datos datos) {
        Context contexto = new Context(ESPANOL_MEXICO);
        contexto.setVariable("asunto", ASUNTO);
        contexto.setVariable("consultorio", datos.consultorio());
        contexto.setVariable("paciente", datos.paciente());
        contexto.setVariable("nutriologo", datos.nutriologo());
        contexto.setVariable("codigo", CodigoInvitacion.formatear(datos.codigo()));
        contexto.setVariable("vence", FORMATO_FECHA.withZone(datos.zonaHoraria()).format(datos.venceEn()));
        return new MensajeCorreo(datos.destinatario(), datos.consultorio(), ASUNTO, motor.process(PLANTILLA, contexto));
    }
}
