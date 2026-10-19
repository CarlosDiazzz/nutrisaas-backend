package mx.nutrisaas.notificaciones.push;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mx.nutrisaas.notificaciones.push.ResultadoPush.Estado;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Envía los push con la API de Expo ({@code POST /--/api/v2/push/send}): lotes de hasta 100 mensajes, tiempo
 * máximo de 5 s y, si hay token de acceso, el encabezado {@code Authorization}. Cada ticket vuelve en el mismo
 * orden que su mensaje. Los registros nunca llevan el token del dispositivo: solo su posición en el lote.
 */
@Component
public class ExpoPushAdaptador implements NotificadorPush {

    private static final Logger log = LoggerFactory.getLogger(ExpoPushAdaptador.class);
    private static final String ESTADO_OK = "ok";
    private static final String ERROR_DISPOSITIVO_NO_REGISTRADO = "DeviceNotRegistered";
    private static final int LOTE_MAXIMO_DE_EXPO = 100;

    private final PushProperties configuracion;
    private final RestClient cliente;

    public ExpoPushAdaptador(PushProperties configuracion) {
        this.configuracion = configuracion;
        // HTTP/1.1: la petición de Expo es un POST pequeño y así no depende de la negociación de HTTP/2.
        HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofMillis(configuracion.tiempoMaximoMs()))
                .build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(Duration.ofMillis(configuracion.tiempoMaximoMs()));
        this.cliente = RestClient.builder().requestFactory(fabrica).build();
    }

    @Override
    public List<ResultadoPush> enviar(List<MensajePush> mensajes) {
        List<ResultadoPush> resultados = new ArrayList<>(mensajes.size());
        int tamano = Math.min(Math.max(configuracion.tamanoDelLote(), 1), LOTE_MAXIMO_DE_EXPO);
        for (int desde = 0; desde < mensajes.size(); desde += tamano) {
            resultados.addAll(enviarLote(mensajes.subList(desde, Math.min(desde + tamano, mensajes.size()))));
        }
        return resultados;
    }

    private List<ResultadoPush> enviarLote(List<MensajePush> lote) {
        try {
            RespuestaExpo respuesta = cliente.post()
                    .uri(configuracion.url())
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .headers(this::agregarAutorizacion)
                    .body(lote.stream().map(this::aCuerpo).toList())
                    .retrieve()
                    .body(RespuestaExpo.class);
            return interpretar(lote, respuesta);
        } catch (RestClientResponseException ex) {
            log.warn("Expo respondió HTTP {} al enviar un lote de {} push", ex.getStatusCode().value(), lote.size());
            return todosConError(lote, "HTTP " + ex.getStatusCode().value());
        } catch (RestClientException ex) {
            // Tiempo agotado, conexión o JSON inválido: la notificación ya está en la bandeja.
            log.warn("Expo no respondió al enviar un lote de {} push ({})", lote.size(), ex.getClass().getSimpleName());
            return todosConError(lote, ex.getClass().getSimpleName());
        }
    }

    private void agregarAutorizacion(HttpHeaders encabezados) {
        String acceso = configuracion.accessToken();
        if (acceso != null && !acceso.isBlank()) {
            encabezados.setBearerAuth(acceso);
        }
    }

    private Map<String, Object> aCuerpo(MensajePush mensaje) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("to", mensaje.token());
        cuerpo.put("title", mensaje.titulo());
        cuerpo.put("body", mensaje.cuerpo());
        cuerpo.put("data", mensaje.data());
        cuerpo.put("sound", "default");
        cuerpo.put("channelId", configuracion.canal());
        cuerpo.put("priority", "high");
        return cuerpo;
    }

    private List<ResultadoPush> interpretar(List<MensajePush> lote, RespuestaExpo respuesta) {
        if (respuesta == null || respuesta.data() == null || respuesta.data().size() != lote.size()) {
            log.warn("Expo devolvió una respuesta inesperada para un lote de {} push", lote.size());
            return todosConError(lote, "respuesta inesperada");
        }
        List<ResultadoPush> resultados = new ArrayList<>(lote.size());
        for (int i = 0; i < lote.size(); i++) {
            resultados.add(aResultado(lote.get(i).token(), respuesta.data().get(i), i));
        }
        return resultados;
    }

    private ResultadoPush aResultado(String token, Ticket ticket, int posicion) {
        if (ESTADO_OK.equals(ticket.status())) {
            return new ResultadoPush(token, Estado.ACEPTADO, ticket.id());
        }
        String error = ticket.details() == null ? null : ticket.details().error();
        if (ERROR_DISPOSITIVO_NO_REGISTRADO.equals(error)) {
            return new ResultadoPush(token, Estado.DISPOSITIVO_NO_REGISTRADO, error);
        }
        log.warn("Expo rechazó el push {} del lote ({})", posicion, error);
        return new ResultadoPush(token, Estado.ERROR, error);
    }

    private static List<ResultadoPush> todosConError(List<MensajePush> lote, String detalle) {
        return lote.stream().map(m -> new ResultadoPush(m.token(), Estado.ERROR, detalle)).toList();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RespuestaExpo(List<Ticket> data) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Ticket(String status, String id, String message, Detalles details) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Detalles(String error) {}
}
