package mx.nutrisaas.agenda.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import mx.nutrisaas.agenda.repository.CitaPorRecordar;
import mx.nutrisaas.shared.correo.MensajeCorreo;
import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

/**
 * Arma el correo de recordatorio con la plantilla HTML. La fecha y la hora se muestran en la
 * zona horaria del consultorio, en español.
 */
@Component
public class PlantillaRecordatorio {

    private static final String PLANTILLA = "correo/recordatorio-cita";
    private static final Locale ESPANOL_MEXICO = Locale.forLanguageTag("es-MX");
    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", ESPANOL_MEXICO);
    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final int DIGITOS_TELEFONO = 10;

    private final TemplateEngine motor;

    public PlantillaRecordatorio(TemplateEngine motor) {
        this.motor = motor;
    }

    public MensajeCorreo armar(CitaPorRecordar cita, Instant ahora) {
        ZoneId zona = ZoneId.of(cita.zonaHoraria());
        LocalDate fechaCita = cita.inicio().atZone(zona).toLocalDate();
        String asunto = "Recordatorio de tu cita " + cuando(fechaCita, ahora.atZone(zona).toLocalDate());

        Context contexto = new Context(ESPANOL_MEXICO);
        contexto.setVariable("asunto", asunto);
        contexto.setVariable("consultorio", cita.consultorio());
        contexto.setVariable("paciente", cita.pacienteNombre());
        contexto.setVariable("fecha", FORMATO_FECHA.withZone(zona).format(cita.inicio()));
        contexto.setVariable(
                "hora", FORMATO_HORA.withZone(zona).format(cita.inicio()) + " a " + FORMATO_HORA.withZone(zona).format(cita.fin()));
        contexto.setVariable("lugar", cita.direccion());
        contexto.setVariable("nutriologo", cita.nutriologo());
        contexto.setVariable("telefono", formatearTelefono(cita.telefono()));

        return new MensajeCorreo(cita.emailContacto(), cita.consultorio(), asunto, motor.process(PLANTILLA, contexto));
    }

    private static String cuando(LocalDate fechaCita, LocalDate hoy) {
        if (fechaCita.equals(hoy)) return "de hoy";
        if (fechaCita.equals(hoy.plusDays(1))) return "de mañana";
        return "del " + FORMATO_FECHA.format(fechaCita);
    }

    private static String formatearTelefono(String telefono) {
        if (telefono == null || telefono.length() != DIGITOS_TELEFONO) {
            return telefono;
        }
        return telefono.substring(0, 3) + " " + telefono.substring(3, 6) + " " + telefono.substring(6);
    }
}
