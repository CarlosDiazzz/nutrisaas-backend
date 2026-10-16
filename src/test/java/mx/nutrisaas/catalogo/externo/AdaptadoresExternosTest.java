package mx.nutrisaas.catalogo.externo;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.tomakehurst.wiremock.WireMockServer;
import mx.nutrisaas.catalogo.domain.FuenteAlimento;
import mx.nutrisaas.shared.exception.ServicioExternoNoDisponibleException;
import mx.nutrisaas.support.ServidorExternoSimulado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Los adaptadores contra respuestas reales guardadas (WireMock); nunca llaman a internet. */
class AdaptadoresExternosTest {

    private static final String RUTA_BUSQUEDA = "/fdc/v1/foods/search";
    private static final int TIEMPO_MAXIMO_MS = 300;

    private WireMockServer servidor;

    @BeforeEach
    void reiniciarServidor() {
        servidor = ServidorExternoSimulado.iniciar();
        servidor.resetAll();
    }

    private UsdaFdcAdaptador usda(String llave, int limitePorHora) {
        return new UsdaFdcAdaptador(new ExternoProperties(
                new ExternoProperties.Usda(
                        ServidorExternoSimulado.url() + "/fdc/v1", llave, TIEMPO_MAXIMO_MS, limitePorHora, "Foundation,SR Legacy", 20),
                null));
    }

    private OpenFoodFactsAdaptador openFoodFacts(String contacto, int limitePorMinuto) {
        return new OpenFoodFactsAdaptador(new ExternoProperties(
                null, new ExternoProperties.OpenFoodFacts(ServidorExternoSimulado.url(), contacto, TIEMPO_MAXIMO_MS, limitePorMinuto)));
    }

    // --- USDA FoodData Central

    @Test
    void usdaDeberiaMapearLaBusquedaPorNumeroDeNutriente() {
        servidor.stubFor(get(urlPathEqualTo(RUTA_BUSQUEDA))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody(ServidorExternoSimulado.respuesta("usda-busqueda-manzana.json"))));

        PaginaExterna pagina = usda("llave", 100).buscar("apple raw", 0);

        assertThat(pagina.totalElementos()).isEqualTo(1628);
        assertThat(pagina.resultados()).extracting(AlimentoExterno::idExterno).containsExactly("168171", "1750340", "171689");
        // SR Legacy: energía en kcal (208) publicada, la 268 en kJ se ignora.
        AlimentoExterno legado = pagina.resultados().get(2);
        assertThat(legado.fuente()).isEqualTo(FuenteAlimento.USDA_FDC);
        assertThat(legado.nombre()).isEqualTo("Apples, raw, without skin");
        assertThat(legado.energiaKcal100g()).isEqualByComparingTo("48");
        assertThat(legado.proteinaG100g()).isEqualByComparingTo("0.27");
        assertThat(legado.lipidosG100g()).isEqualByComparingTo("0.13");
        assertThat(legado.hidratosG100g()).isEqualByComparingTo("12.8");
    }

    @Test
    void usdaDeberiaUsarLaEnergiaDeAtwaterEnFoundationFoods() {
        servidor.stubFor(get(urlPathEqualTo(RUTA_BUSQUEDA))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody(ServidorExternoSimulado.respuesta("usda-busqueda-manzana.json"))));

        AlimentoExterno fuji = usda("llave", 100).buscar("apple raw", 0).resultados().get(1);

        // Foundation no publica el 208: se toma el 957 (Atwater, factores generales).
        assertThat(fuji.energiaKcal100g()).isEqualByComparingTo("64.7");
        assertThat(fuji.hidratosG100g()).isEqualByComparingTo("15.7");
    }

    @Test
    void usdaDeberiaEnviarLaLlaveEnElEncabezadoYLosTiposDeDatosEnLaBusqueda() {
        servidor.stubFor(get(urlPathEqualTo(RUTA_BUSQUEDA))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody(ServidorExternoSimulado.respuesta("usda-busqueda-manzana.json"))));

        usda("mi-llave", 100).buscar("apple", 2);

        servidor.verify(getRequestedFor(urlPathEqualTo(RUTA_BUSQUEDA))
                .withHeader("X-Api-Key", equalTo("mi-llave"))
                .withQueryParam("query", equalTo("apple"))
                .withQueryParam("dataType", equalTo("Foundation,SR Legacy"))
                .withQueryParam("pageNumber", equalTo("3"))
                .withQueryParam("pageSize", equalTo("20")));
        // La llave nunca viaja en la URL, para que no quede en logs de proxys.
        assertThat(servidor.findAll(getRequestedFor(urlPathEqualTo(RUTA_BUSQUEDA))).get(0).getUrl())
                .doesNotContain("api_key")
                .doesNotContain("mi-llave");
    }

    @Test
    void usdaDeberiaMapearElDetalleConSuFormatoDistinto() {
        servidor.stubFor(get(urlPathEqualTo("/fdc/v1/food/1750340"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody(ServidorExternoSimulado.respuesta("usda-detalle-1750340.json"))));

        AlimentoExterno fuji = usda("llave", 100).obtener("1750340").orElseThrow();

        assertThat(fuji.nombre()).startsWith("Apples, fuji");
        assertThat(fuji.energiaKcal100g()).isNotNull();
        // El detalle trae 15.6511625: se redondea a 2 decimales como la columna.
        assertThat(fuji.hidratosG100g()).isEqualByComparingTo("15.65");
    }

    @Test
    void usdaDeberiaDevolverVacioCuandoElAlimentoNoExiste() {
        servidor.stubFor(get(urlPathEqualTo("/fdc/v1/food/1")).willReturn(aResponse().withStatus(404)));

        assertThat(usda("llave", 100).obtener("1")).isEmpty();
    }

    @Test
    void usdaDeberiaResponder503CuandoLaFuenteDevuelve429() {
        servidor.stubFor(get(urlPathEqualTo(RUTA_BUSQUEDA)).willReturn(aResponse().withStatus(429)));

        assertThatThrownBy(() -> usda("llave", 100).buscar("apple", 0))
                .isInstanceOf(ServicioExternoNoDisponibleException.class)
                .hasMessage("La base de alimentos externa no está disponible; intenta más tarde.");
    }

    @Test
    void usdaDeberiaResponder503ConErrorDelServidor() {
        servidor.stubFor(get(urlPathEqualTo(RUTA_BUSQUEDA)).willReturn(aResponse().withStatus(500)));

        assertThatThrownBy(() -> usda("llave", 100).buscar("apple", 0)).isInstanceOf(ServicioExternoNoDisponibleException.class);
    }

    @Test
    void usdaDeberiaResponder503CuandoSeAgotaElTiempoMaximo() {
        servidor.stubFor(get(urlPathEqualTo(RUTA_BUSQUEDA))
                .willReturn(aResponse().withStatus(200).withFixedDelay(TIEMPO_MAXIMO_MS * 4).withBody("{}")));

        assertThatThrownBy(() -> usda("llave", 100).buscar("apple", 0)).isInstanceOf(ServicioExternoNoDisponibleException.class);
    }

    @Test
    void usdaDeberiaResponder503CuandoLaRespuestaNoEsJson() {
        servidor.stubFor(get(urlPathEqualTo(RUTA_BUSQUEDA))
                .willReturn(aResponse().withHeader("Content-Type", "application/json").withBody("<html>mantenimiento</html>")));

        assertThatThrownBy(() -> usda("llave", 100).buscar("apple", 0)).isInstanceOf(ServicioExternoNoDisponibleException.class);
    }

    @Test
    void usdaDeberiaRespetarSuLimiteLocalAntesDeLlamarALaFuente() {
        servidor.stubFor(get(urlPathEqualTo(RUTA_BUSQUEDA))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody(ServidorExternoSimulado.respuesta("usda-busqueda-manzana.json"))));
        UsdaFdcAdaptador adaptador = usda("llave", 2);

        adaptador.buscar("apple", 0);
        adaptador.buscar("apple", 1);

        assertThatThrownBy(() -> adaptador.buscar("apple", 2)).isInstanceOf(ServicioExternoNoDisponibleException.class);
        assertThat(servidor.findAll(getRequestedFor(urlPathEqualTo(RUTA_BUSQUEDA)))).hasSize(2);
    }

    @Test
    void usdaSinLlaveDeberiaQuedarComoNoConfigurada() {
        assertThat(usda("", 100).estaConfigurada()).isFalse();
        assertThat(usda("   ", 100).estaConfigurada()).isFalse();
        assertThat(usda("llave", 100).estaConfigurada()).isTrue();
    }

    @Test
    void elCortacircuitosDeberiaAbrirseTrasVariasFallasSeguidas() {
        servidor.stubFor(get(urlPathEqualTo(RUTA_BUSQUEDA)).willReturn(aResponse().withStatus(500)));
        UsdaFdcAdaptador adaptador = usda("llave", 100);

        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> adaptador.buscar("apple", 0)).isInstanceOf(ServicioExternoNoDisponibleException.class);
        }
        assertThatThrownBy(() -> adaptador.buscar("apple", 0)).isInstanceOf(ServicioExternoNoDisponibleException.class);

        // Con el circuito abierto la sexta llamada ya no llega a la fuente.
        assertThat(servidor.findAll(getRequestedFor(urlPathEqualTo(RUTA_BUSQUEDA)))).hasSize(5);
    }

    // --- Open Food Facts

    @Test
    void openFoodFactsDeberiaMapearUnProductoPorCodigoDeBarras() {
        servidor.stubFor(get(urlPathEqualTo("/api/v2/product/3017620422003.json"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody(ServidorExternoSimulado.respuesta("off-producto-nutella.json"))));

        AlimentoExterno nutella = openFoodFacts("pruebas@nutrisaas.mx", 10).obtener("3017620422003").orElseThrow();

        assertThat(nutella.fuente()).isEqualTo(FuenteAlimento.OPEN_FOOD_FACTS);
        assertThat(nutella.idExterno()).isEqualTo("3017620422003");
        assertThat(nutella.nombre()).isEqualTo("Nutella");
        assertThat(nutella.marca()).isEqualTo("Nutella, Ferrero");
        assertThat(nutella.energiaKcal100g()).isEqualByComparingTo("539");
        assertThat(nutella.proteinaG100g()).isEqualByComparingTo("6.3");
        assertThat(nutella.lipidosG100g()).isEqualByComparingTo("30.9");
        assertThat(nutella.hidratosG100g()).isEqualByComparingTo("57.5");
    }

    @Test
    void openFoodFactsDeberiaIdentificarseConUserAgentPropio() {
        servidor.stubFor(get(urlPathEqualTo("/api/v2/product/3017620422003.json"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody(ServidorExternoSimulado.respuesta("off-producto-nutella.json"))));

        openFoodFacts("pruebas@nutrisaas.mx", 10).obtener("3017620422003");

        servidor.verify(getRequestedFor(urlPathEqualTo("/api/v2/product/3017620422003.json"))
                .withHeader("User-Agent", equalTo("NutriSaaS/0.2 (pruebas@nutrisaas.mx)")));
    }

    @Test
    void openFoodFactsDeberiaDevolverVacioSiElProductoNoExisteOElCodigoEsInvalido() {
        servidor.stubFor(get(urlPathEqualTo("/api/v2/product/7501055363057.json"))
                .willReturn(aResponse().withStatus(404).withBody(ServidorExternoSimulado.respuesta("off-no-encontrado.json"))));
        servidor.stubFor(get(urlPathEqualTo("/api/v2/product/0000000000000.json"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody(ServidorExternoSimulado.respuesta("off-codigo-invalido.json"))));
        OpenFoodFactsAdaptador adaptador = openFoodFacts("pruebas@nutrisaas.mx", 10);

        assertThat(adaptador.obtener("7501055363057")).isEmpty();
        assertThat(adaptador.obtener("0000000000000")).isEmpty();
    }

    @Test
    void openFoodFactsDeberiaCalcularLaEnergiaCuandoFaltaLaPublicada() {
        servidor.stubFor(get(urlPathEqualTo("/api/v2/product/12345678.json"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"status":1,"code":"12345678","product":{"code":"12345678","product_name":"Galleta",
                                 "nutriments":{"proteins_100g":6,"fat_100g":10,"carbohydrates_100g":70}}}""")));

        AlimentoExterno galleta = openFoodFacts("pruebas@nutrisaas.mx", 10).obtener("12345678").orElseThrow();

        // 4·6 + 9·10 + 4·70 = 394 kcal
        assertThat(galleta.energiaKcal100g()).isEqualByComparingTo("394");
        assertThat(galleta.marca()).isNull();
    }

    @Test
    void openFoodFactsDeberiaConvertirKilojoulesAKilocalorias() {
        servidor.stubFor(get(urlPathEqualTo("/api/v2/product/87654321.json"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"status":1,"code":"87654321","product":{"code":"87654321","product_name":"Jugo",
                                 "nutriments":{"energy_100g":184,"carbohydrates_100g":10}}}""")));

        AlimentoExterno jugo = openFoodFacts("pruebas@nutrisaas.mx", 10).obtener("87654321").orElseThrow();

        assertThat(jugo.energiaKcal100g()).isEqualByComparingTo("43.98");
    }

    @Test
    void openFoodFactsDeberiaResponder503ConLimiteTiempoOError() {
        servidor.stubFor(get(urlPathEqualTo("/api/v2/product/11111111.json")).willReturn(aResponse().withStatus(429)));
        servidor.stubFor(get(urlPathEqualTo("/api/v2/product/22222222.json"))
                .willReturn(aResponse().withFixedDelay(TIEMPO_MAXIMO_MS * 4).withBody("{}")));
        OpenFoodFactsAdaptador adaptador = openFoodFacts("pruebas@nutrisaas.mx", 10);

        assertThatThrownBy(() -> adaptador.obtener("11111111")).isInstanceOf(ServicioExternoNoDisponibleException.class);
        assertThatThrownBy(() -> adaptador.obtener("22222222")).isInstanceOf(ServicioExternoNoDisponibleException.class);
    }

    @Test
    void openFoodFactsDeberiaRespetarSuLimiteLocalPorMinuto() {
        servidor.stubFor(get(urlPathEqualTo("/api/v2/product/3017620422003.json"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody(ServidorExternoSimulado.respuesta("off-producto-nutella.json"))));
        OpenFoodFactsAdaptador adaptador = openFoodFacts("pruebas@nutrisaas.mx", 1);

        adaptador.obtener("3017620422003");

        assertThatThrownBy(() -> adaptador.obtener("3017620422003")).isInstanceOf(ServicioExternoNoDisponibleException.class);
    }

    @Test
    void openFoodFactsSinContactoDeberiaQuedarComoNoConfiguradaYNoBuscarPorTexto() {
        OpenFoodFactsAdaptador sinContacto = openFoodFacts("", 10);

        assertThat(sinContacto.estaConfigurada()).isFalse();
        assertThat(sinContacto.admiteBusquedaPorTexto()).isFalse();
        assertThatThrownBy(() -> sinContacto.buscar("nutella", 0)).isInstanceOf(UnsupportedOperationException.class);
    }
}
