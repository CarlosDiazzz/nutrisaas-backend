package mx.nutrisaas.catalogo.externo;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.function.Supplier;
import mx.nutrisaas.shared.exception.ServicioExternoNoDisponibleException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** Utilidades comunes de los adaptadores: cliente con tiempo máximo y traducción de errores HTTP. */
final class ClienteHttpExterno {

    private static final Logger log = LoggerFactory.getLogger(ClienteHttpExterno.class);

    private ClienteHttpExterno() {}

    /** Cliente con el mismo tiempo máximo para conectar y para esperar la respuesta (5 s por defecto). */
    static RestClient crear(String urlBase, int tiempoMaximoMs) {
        // HTTP/1.1: con la negociación a HTTP/2 (h2c) contra el servidor simulado, un arranque en frío agotaba el tiempo.
        HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofMillis(tiempoMaximoMs))
                .build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(Duration.ofMillis(tiempoMaximoMs));
        return RestClient.builder().baseUrl(urlBase).requestFactory(fabrica).build();
    }

    /**
     * Ejecuta la llamada y convierte cualquier falla (429, 5xx, tiempo agotado, conexión, JSON inválido) en
     * {@link ServicioExternoNoDisponibleException}. El 404 lo debe atender quien llama, antes de llegar aquí.
     */
    static <T> T traducirErrores(String fuente, Supplier<T> llamada) {
        try {
            return llamada.get();
        } catch (RestClientResponseException ex) {
            // Solo se registra el código: la URL y el cuerpo podrían traer datos de la consulta.
            log.warn("{} respondió HTTP {}", fuente, ex.getStatusCode().value());
            throw new ServicioExternoNoDisponibleException(ex);
        } catch (RestClientException ex) {
            log.warn("{} no respondió ({})", fuente, ex.getClass().getSimpleName());
            throw new ServicioExternoNoDisponibleException(ex);
        }
    }
}
