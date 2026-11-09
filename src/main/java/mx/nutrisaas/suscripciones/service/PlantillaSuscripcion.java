package mx.nutrisaas.suscripciones.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import mx.nutrisaas.shared.correo.MensajeCorreo;
import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

/** Arma los correos de la suscripción: el aviso de vencimiento al nutriólogo y la solicitud de cambio de plan al administrador. */
@Component
public class PlantillaSuscripcion {

    private static final String REMITENTE = "NutriSaaS";
    private static final Locale ESPANOL_MEXICO = Locale.forLanguageTag("es-MX");
    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", ESPANOL_MEXICO);

    private final TemplateEngine motor;

    public PlantillaSuscripcion(TemplateEngine motor) {
        this.motor = motor;
    }

    /** @param diasParaVencer 7, 1 o 0 (el último día con servicio) */
    public record DatosAviso(
            String destinatario,
            String nombre,
            String consultorio,
            String plan,
            boolean esPrueba,
            LocalDate vence,
            int diasParaVencer,
            String instruccionesPago,
            String urlSuscripcion) {}

    public record DatosSolicitud(
            String destinatario,
            String consultorio,
            String responsable,
            String correoResponsable,
            String planActual,
            String planSolicitado,
            String comentario) {}

    public MensajeCorreo avisoDeVencimiento(DatosAviso datos) {
        String asunto = switch (datos.diasParaVencer()) {
            case 0 -> "Tu suscripción de NutriSaaS venció hoy";
            case 1 -> "Tu suscripción de NutriSaaS vence mañana";
            default -> "Tu suscripción de NutriSaaS vence en %d días".formatted(datos.diasParaVencer());
        };
        String aviso = switch (datos.diasParaVencer()) {
            case 0 -> "Hoy es el último día de tu suscripción de NutriSaaS.";
            case 1 -> "Tu suscripción de NutriSaaS vence mañana.";
            default -> "Tu suscripción de NutriSaaS vence en %d días.".formatted(datos.diasParaVencer());
        };
        Context contexto = new Context(ESPANOL_MEXICO);
        contexto.setVariable("asunto", asunto);
        contexto.setVariable("aviso", aviso);
        contexto.setVariable("nombre", datos.nombre());
        contexto.setVariable("consultorio", datos.consultorio());
        contexto.setVariable("plan", datos.plan());
        contexto.setVariable("esPrueba", datos.esPrueba());
        contexto.setVariable("vence", FORMATO_FECHA.format(datos.vence()));
        contexto.setVariable("instruccionesPago", datos.instruccionesPago());
        contexto.setVariable("urlSuscripcion", datos.urlSuscripcion());
        return new MensajeCorreo(datos.destinatario(), REMITENTE, asunto, motor.process("correo/aviso-vencimiento", contexto));
    }

    public MensajeCorreo solicitudDeCambio(DatosSolicitud datos) {
        String asunto = "Solicitud de cambio de plan: " + datos.consultorio();
        Context contexto = new Context(ESPANOL_MEXICO);
        contexto.setVariable("asunto", asunto);
        contexto.setVariable("consultorio", datos.consultorio());
        contexto.setVariable("responsable", datos.responsable());
        contexto.setVariable("correoResponsable", datos.correoResponsable());
        contexto.setVariable("planActual", datos.planActual());
        contexto.setVariable("planSolicitado", datos.planSolicitado());
        contexto.setVariable("comentario", datos.comentario() == null || datos.comentario().isBlank() ? null : datos.comentario().trim());
        return new MensajeCorreo(datos.destinatario(), REMITENTE, asunto, motor.process("correo/solicitud-cambio-plan", contexto));
    }
}
