package mx.nutrisaas.support;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Servidor WireMock que hace de USDA y Open Food Facts en las pruebas: ninguna prueba llama a internet.
 * Se inicia una vez por ejecución y comparten el puerto todos los contextos de Spring.
 */
public final class ServidorExternoSimulado {

    private static WireMockServer servidor;

    private ServidorExternoSimulado() {}

    public static synchronized WireMockServer iniciar() {
        if (servidor == null) {
            servidor = new WireMockServer(WireMockConfiguration.options().dynamicPort());
            servidor.start();
        }
        return servidor;
    }

    public static String url() {
        return "http://localhost:" + iniciar().port();
    }

    /** JSON real de una respuesta de la fuente, guardado en {@code src/test/resources/externo/}. */
    public static String respuesta(String archivo) {
        try {
            return Files.readString(Path.of("src/test/resources/externo", archivo), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new UncheckedIOException("No se pudo leer la respuesta de prueba " + archivo, ex);
        }
    }
}
