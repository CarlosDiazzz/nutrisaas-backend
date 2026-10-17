package mx.nutrisaas.planes.pdf;

import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

/**
 * PDF con Thymeleaf (maqueta XHTML con tablas, sin flexbox ni grid) y OpenHTMLtoPDF. La fuente Inter se incrusta
 * desde {@code resources/fonts}; los acentos y las fracciones (½ ⅓ ⅔) salen de ahí.
 */
@Component
public class OpenHtmlToPdfGeneradorPlan implements GeneradorPdfPlan {

    private static final String PLANTILLA = "pdf/plan-alimentacion";
    private static final String FAMILIA_DE_FUENTE = "Inter";
    private static final Map<Integer, String> ARCHIVOS_DE_FUENTE =
            Map.of(400, "Inter-Regular.ttf", 600, "Inter-SemiBold.ttf", 700, "Inter-Bold.ttf");

    private final TemplateEngine motor;

    public OpenHtmlToPdfGeneradorPlan(TemplateEngine motor) {
        this.motor = motor;
    }

    @Override
    public byte[] generar(PlanPdfModelo modelo) {
        Context contexto = new Context();
        contexto.setVariable("m", modelo);
        String html = motor.process(PLANTILLA, contexto);
        try (ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            PdfRendererBuilder constructor = new PdfRendererBuilder();
            constructor.useFastMode();
            ARCHIVOS_DE_FUENTE.forEach((peso, archivo) ->
                    constructor.useFont(() -> abrirFuente(archivo), FAMILIA_DE_FUENTE, peso, FontStyle.NORMAL, true));
            constructor.withHtmlContent(html, null);
            constructor.toStream(salida);
            constructor.run();
            return salida.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException("No se pudo generar el PDF del plan", ex);
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo generar el PDF del plan", ex);
        }
    }

    private static InputStream abrirFuente(String archivo) {
        try {
            return new ClassPathResource("fonts/" + archivo).getInputStream();
        } catch (IOException ex) {
            throw new UncheckedIOException("Falta la fuente " + archivo, ex);
        }
    }
}
