package mx.nutrisaas.agenda;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import mx.nutrisaas.agenda.repository.CitaPorRecordar;
import mx.nutrisaas.agenda.service.PlantillaRecordatorio;
import mx.nutrisaas.shared.correo.MensajeCorreo;
import org.junit.jupiter.api.Test;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

class PlantillaRecordatorioTest {

    // 16:00Z del 1 de marzo de 2027 = 10:00 en la Ciudad de México.
    private static final Instant INICIO = Instant.parse("2027-03-01T16:00:00Z");
    private static final Instant FIN = INICIO.plusSeconds(45 * 60);

    private final PlantillaRecordatorio plantilla = new PlantillaRecordatorio(motor());

    private static SpringTemplateEngine motor() {
        ClassLoaderTemplateResolver resolvedor = new ClassLoaderTemplateResolver();
        resolvedor.setPrefix("templates/");
        resolvedor.setSuffix(".html");
        resolvedor.setCharacterEncoding("UTF-8");
        SpringTemplateEngine motor = new SpringTemplateEngine();
        motor.setTemplateResolver(resolvedor);
        return motor;
    }

    private static CitaPorRecordar cita(String paciente, String direccion, String telefono) {
        return new CitaPorRecordar(
                1L, INICIO, FIN, paciente, "ana.lopez@correo.com", "NutriSalud", "America/Mexico_City",
                telefono, direccion, "Laura Méndez Torres", null);
    }

    @Test
    void deberiaMostrarFechaYHoraEnLaZonaDelConsultorioEnEspanol() {
        MensajeCorreo correo = plantilla.armar(
                cita("Ana", "Calle Macedonio Alcalá 100, Centro", "9511002030"), Instant.parse("2027-02-28T16:00:00Z"));

        assertThat(correo.cuerpoHtml())
                .contains("lunes 1 de marzo de 2027", "10:00 a 10:45", "Calle Macedonio Alcalá 100, Centro")
                .contains("Laura Méndez Torres", "951 100 2030", "Hola <b>Ana</b>");
        assertThat(correo.para()).isEqualTo("ana.lopez@correo.com");
        assertThat(correo.nombreRemitente()).isEqualTo("NutriSalud");
    }

    @Test
    void deberiaElegirElAsuntoSegunElDiaDeLaCita() {
        CitaPorRecordar cita = cita("Ana", null, null);

        assertThat(plantilla.armar(cita, Instant.parse("2027-02-28T16:00:00Z")).asunto())
                .isEqualTo("Recordatorio de tu cita de mañana");
        assertThat(plantilla.armar(cita, Instant.parse("2027-03-01T13:00:00Z")).asunto())
                .isEqualTo("Recordatorio de tu cita de hoy");
        assertThat(plantilla.armar(cita, Instant.parse("2027-02-20T16:00:00Z")).asunto())
                .isEqualTo("Recordatorio de tu cita del lunes 1 de marzo de 2027");
    }

    @Test
    void deberiaUsarElDiaLocalYNoElDeUtcParaDecidirSiEsDeMananaOHoy() {
        // 02:00Z del 2 de marzo todavía es el 1 de marzo (20:00) en México.
        CitaPorRecordar tarde = new CitaPorRecordar(
                1L, Instant.parse("2027-03-02T02:00:00Z"), Instant.parse("2027-03-02T02:45:00Z"), "Ana",
                "ana@correo.com", "NutriSalud", "America/Mexico_City", null, null, "Laura", null);

        assertThat(plantilla.armar(tarde, Instant.parse("2027-03-01T14:00:00Z")).asunto()).endsWith("de hoy");
    }

    @Test
    void deberiaOmitirElLugarYElTelefonoCuandoElConsultorioNoLosTiene() {
        MensajeCorreo correo = plantilla.armar(cita("Ana", null, null), Instant.parse("2027-02-28T16:00:00Z"));

        assertThat(correo.cuerpoHtml()).doesNotContain("Lugar:").doesNotContain("comunícate al");
    }

    @Test
    void deberiaEscaparElHtmlDeLosDatosQueEscribeElUsuario() {
        MensajeCorreo correo = plantilla.armar(
                cita("<script>alert(1)</script>", "<img src=x onerror=alert(1)>", null), Instant.parse("2027-02-28T16:00:00Z"));

        assertThat(correo.cuerpoHtml()).doesNotContain("<script>alert(1)</script>").doesNotContain("<img src=x");
        assertThat(correo.cuerpoHtml()).contains("&lt;script&gt;");
    }
}
