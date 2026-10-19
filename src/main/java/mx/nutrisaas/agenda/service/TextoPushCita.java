package mx.nutrisaas.agenda.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import mx.nutrisaas.agenda.repository.CitaPorRecordar;
import org.springframework.stereotype.Component;

/** Título y mensaje del push que recuerda una cita; la fecha y la hora van en la zona del consultorio. */
@Component
public class TextoPushCita {

    private static final Locale ESPANOL_MEXICO = Locale.forLanguageTag("es-MX");
    private static final DateTimeFormatter FORMATO_DIA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ESPANOL_MEXICO);
    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm");

    public record Texto(String titulo, String mensaje) {}

    /** «Tu cita es mañana» / «Tu cita es hoy» y «jueves 18 de marzo a las 10:00 con Laura Méndez en NutriSalud.». */
    public Texto armar(CitaPorRecordar cita, Instant ahora) {
        ZoneId zona = ZoneId.of(cita.zonaHoraria());
        LocalDate hoy = ahora.atZone(zona).toLocalDate();
        LocalDate dia = cita.inicio().atZone(zona).toLocalDate();
        String titulo = dia.equals(hoy) ? "Tu cita es hoy" : dia.equals(hoy.plusDays(1)) ? "Tu cita es mañana" : "Tienes una cita próxima";
        String mensaje = "%s a las %s con %s en %s."
                .formatted(FORMATO_DIA.format(dia), FORMATO_HORA.withZone(zona).format(cita.inicio()), cita.nutriologo(), cita.consultorio());
        return new Texto(titulo, mensaje);
    }
}
