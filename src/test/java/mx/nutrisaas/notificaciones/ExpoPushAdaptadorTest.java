package mx.nutrisaas.notificaciones;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import mx.nutrisaas.notificaciones.push.ExpoPushAdaptador;
import mx.nutrisaas.notificaciones.push.MensajePush;
import mx.nutrisaas.notificaciones.push.PushProperties;
import mx.nutrisaas.notificaciones.push.ResultadoPush;
import mx.nutrisaas.notificaciones.push.ResultadoPush.Estado;
import mx.nutrisaas.support.ServidorExternoSimulado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** El adaptador contra un Expo simulado (WireMock): ninguna prueba llama a internet. */
class ExpoPushAdaptadorTest {

    private static final String RUTA = "/--/api/v2/push/send";
    private static final int TIEMPO_MAXIMO_MS = 1000;

    private WireMockServer servidor;

    @BeforeEach
    void reiniciarServidor() {
        servidor = ServidorExternoSimulado.iniciar();
        servidor.resetAll();
    }

    private ExpoPushAdaptador adaptador(String accessToken, int lote) {
        return new ExpoPushAdaptador(new PushProperties(
                ServidorExternoSimulado.url() + RUTA, accessToken, TIEMPO_MAXIMO_MS, lote, "default"));
    }

    private static MensajePush mensaje(String token) {
        return new MensajePush(token, "Tienes un plan nuevo", "Laura Méndez activó tu plan «Plan febrero 2027».", Map.of("tipo", "PLAN", "id", 39));
    }

    /** Expo responde siempre con application/json. */
    private static com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder json(String cuerpo) {
        return aResponse().withHeader("Content-Type", "application/json").withBody(cuerpo);
    }

    private static String ticketsOk(int cantidad) {
        List<String> tickets = new ArrayList<>();
        for (int i = 0; i < cantidad; i++) {
            tickets.add("{\"status\":\"ok\",\"id\":\"recibo-" + i + "\"}");
        }
        return "{\"data\":[" + String.join(",", tickets) + "]}";
    }

    @Test
    void deberiaEnviarElMensajeConElFormatoDeExpoYAceptarElTicket() {
        servidor.stubFor(post(urlPathEqualTo(RUTA))
                .willReturn(json(ticketsOk(1))));

        List<ResultadoPush> resultados = adaptador("", 100).enviar(List.of(mensaje("ExponentPushToken[abc]")));

        assertThat(resultados).singleElement().satisfies(r -> {
            assertThat(r.estado()).isEqualTo(Estado.ACEPTADO);
            assertThat(r.token()).isEqualTo("ExponentPushToken[abc]");
        });
        servidor.verify(postRequestedFor(urlPathEqualTo(RUTA))
                .withHeader("Content-Type", equalTo("application/json"))
                .withRequestBody(equalToJson("""
                        [{"to":"ExponentPushToken[abc]","title":"Tienes un plan nuevo",
                          "body":"Laura Méndez activó tu plan «Plan febrero 2027».",
                          "data":{"tipo":"PLAN","id":39},"sound":"default","channelId":"default","priority":"high"}]""")));
    }

    @Test
    void sinTokenDeAccesoNoDeberiaMandarAuthorizationYConEllUsaBearer() {
        servidor.stubFor(post(urlPathEqualTo(RUTA)).willReturn(json(ticketsOk(1))));

        adaptador("", 100).enviar(List.of(mensaje("ExponentPushToken[a]")));
        adaptador("secreto-de-eas", 100).enviar(List.of(mensaje("ExponentPushToken[b]")));

        List<LoggedRequest> peticiones = servidor.findAll(postRequestedFor(urlPathEqualTo(RUTA)));
        assertThat(peticiones.get(0).containsHeader("Authorization")).isFalse();
        assertThat(peticiones.get(1).getHeader("Authorization")).isEqualTo("Bearer secreto-de-eas");
    }

    @Test
    void unDispositivoNoRegistradoDeberiaMarcarseParaBorrarlo() {
        servidor.stubFor(post(urlPathEqualTo(RUTA)).willReturn(json("""
                {"data":[{"status":"ok","id":"r1"},
                         {"status":"error","message":"no existe","details":{"error":"DeviceNotRegistered"}},
                         {"status":"error","message":"muy grande","details":{"error":"MessageTooBig"}}]}""")));

        List<ResultadoPush> resultados = adaptador("", 100)
                .enviar(List.of(mensaje("ExponentPushToken[a]"), mensaje("ExponentPushToken[b]"), mensaje("ExponentPushToken[c]")));

        assertThat(resultados).extracting(ResultadoPush::estado)
                .containsExactly(Estado.ACEPTADO, Estado.DISPOSITIVO_NO_REGISTRADO, Estado.ERROR);
        assertThat(resultados.get(1).token()).isEqualTo("ExponentPushToken[b]");
        assertThat(resultados.get(2).detalle()).isEqualTo("MessageTooBig");
    }

    @Test
    void deberiaPartirLosEnviosEnLotesDelTamanoConfigurado() {
        servidor.stubFor(post(urlPathEqualTo(RUTA)).willReturn(json(ticketsOk(1))));

        List<ResultadoPush> resultados = adaptador("", 1).enviar(List.of(
                mensaje("ExponentPushToken[a]"), mensaje("ExponentPushToken[b]"), mensaje("ExponentPushToken[c]")));

        assertThat(resultados).hasSize(3).allMatch(r -> r.estado() == Estado.ACEPTADO);
        assertThat(servidor.findAll(postRequestedFor(urlPathEqualTo(RUTA)))).hasSize(3);
    }

    @Test
    void unLoteConfiguradoDeMasDe100SeRecortaAlMaximoDeExpo() {
        List<MensajePush> mensajes = new ArrayList<>();
        for (int i = 0; i < 150; i++) {
            mensajes.add(mensaje("ExponentPushToken[" + i + "]"));
        }
        servidor.stubFor(post(urlPathEqualTo(RUTA)).inScenario("dos lotes").whenScenarioStateIs("Started")
                .willReturn(json(ticketsOk(100))).willSetStateTo("segundo"));
        servidor.stubFor(post(urlPathEqualTo(RUTA)).inScenario("dos lotes").whenScenarioStateIs("segundo")
                .willReturn(json(ticketsOk(50))));

        List<ResultadoPush> resultados = adaptador("", 500).enviar(mensajes);

        List<LoggedRequest> peticiones = servidor.findAll(postRequestedFor(urlPathEqualTo(RUTA)));
        assertThat(peticiones).hasSize(2);
        assertThat(peticiones.get(0).getBodyAsString()).contains("ExponentPushToken[99]").doesNotContain("ExponentPushToken[100]");
        assertThat(resultados).hasSize(150).allMatch(r -> r.estado() == Estado.ACEPTADO);
    }

    @Test
    void unTiempoAgotadoNoDeberiaLanzarExcepcionYDevuelveErrorParaCadaMensaje() {
        servidor.stubFor(post(urlPathEqualTo(RUTA)).willReturn(json(ticketsOk(1)).withFixedDelay(TIEMPO_MAXIMO_MS * 2)));

        List<ResultadoPush> resultados = adaptador("", 100).enviar(List.of(mensaje("ExponentPushToken[a]")));

        assertThat(resultados).singleElement().satisfies(r -> assertThat(r.estado()).isEqualTo(Estado.ERROR));
    }

    @Test
    void unaRespuestaHttpDeErrorOMalformadaDeberiaDevolverErrorSinLanzarExcepcion() {
        servidor.stubFor(post(urlPathEqualTo(RUTA)).willReturn(aResponse().withStatus(503)));
        assertThat(adaptador("", 100).enviar(List.of(mensaje("ExponentPushToken[a]"))))
                .singleElement().satisfies(r -> {
                    assertThat(r.estado()).isEqualTo(Estado.ERROR);
                    assertThat(r.detalle()).isEqualTo("HTTP 503");
                });

        servidor.stubFor(post(urlPathEqualTo(RUTA)).willReturn(json("no es json")));
        assertThat(adaptador("", 100).enviar(List.of(mensaje("ExponentPushToken[a]"))))
                .singleElement().satisfies(r -> assertThat(r.estado()).isEqualTo(Estado.ERROR));

        servidor.stubFor(post(urlPathEqualTo(RUTA)).willReturn(json("{\"errors\":[{\"code\":\"PUSH_TOO_MANY_NOTIFICATIONS\"}]}")));
        assertThat(adaptador("", 100).enviar(List.of(mensaje("ExponentPushToken[a]"))))
                .singleElement().satisfies(r -> assertThat(r.estado()).isEqualTo(Estado.ERROR));
    }

    @Test
    void sinMensajesNoDeberiaLlamarAExpo() {
        assertThat(adaptador("", 100).enviar(List.of())).isEmpty();
        assertThat(servidor.getAllServeEvents()).isEmpty();
    }
}
