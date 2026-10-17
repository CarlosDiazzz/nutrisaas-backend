package mx.nutrisaas.catalogo;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import java.util.HashMap;
import java.util.Map;
import mx.nutrisaas.catalogo.externo.OpenFoodFactsAdaptador;
import mx.nutrisaas.catalogo.externo.UsdaFdcAdaptador;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.PruebaDeIntegracion;
import mx.nutrisaas.support.ServidorExternoSimulado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Importar alimentos de USDA / Open Food Facts (simulados con WireMock) y aislarlos por consultorio. */
@PruebaDeIntegracion
class ImportarAlimentosIntegrationTest {

    private static final String BUSQUEDA = "/fdc/v1/foods/search";
    private static final String MENSAJE_503 = "La base de alimentos externa no está disponible; intenta más tarde.";

    private final MockMvc mockMvc;
    private final ObjectMapper json;
    private final JdbcTemplate jdbc;
    private final CacheManager cacheManager;
    private final ClienteApi api;
    private final UsdaFdcAdaptador usda;
    private final OpenFoodFactsAdaptador openFoodFacts;
    private final WireMockServer externo = ServidorExternoSimulado.iniciar();

    @Autowired
    ImportarAlimentosIntegrationTest(
            MockMvc mockMvc,
            ObjectMapper json,
            JdbcTemplate jdbc,
            CacheManager cacheManager,
            UsdaFdcAdaptador usda,
            OpenFoodFactsAdaptador openFoodFacts) {
        this.usda = usda;
        this.openFoodFacts = openFoodFacts;
        this.mockMvc = mockMvc;
        this.json = json;
        this.jdbc = jdbc;
        this.cacheManager = cacheManager;
        this.api = new ClienteApi(mockMvc, json);
    }

    @BeforeEach
    void reiniciarFuentes() {
        externo.resetAll();
        // Los casos de 503 dejan fallas en el cortacircuitos compartido; cada caso empieza con la fuente sana.
        usda.reiniciarProteccion();
        openFoodFacts.reiniciarProteccion();
        cacheManager.getCacheNames().stream()
                .filter(nombre -> nombre.startsWith("externo-"))
                .forEach(nombre -> cacheManager.getCache(nombre).clear());
    }

    private void simularBusquedaDeManzanas() {
        externo.stubFor(WireMock.get(urlPathEqualTo(BUSQUEDA))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody(ServidorExternoSimulado.respuesta("usda-busqueda-manzana.json"))));
    }

    private short subgrupo(String nombre) {
        return jdbc.queryForObject("SELECT id FROM subgrupos_alimento WHERE nombre = ?", Short.class, nombre);
    }

    private MockHttpServletRequestBuilder conJson(MockHttpServletRequestBuilder peticion, Sesion sesion, Object cuerpo) throws Exception {
        return ClienteApi.conSesion(peticion, sesion).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(cuerpo));
    }

    private Map<String, Object> importacionUsda(String fdcId, String nombre) {
        Map<String, Object> cuerpo = new HashMap<>();
        cuerpo.put("fuente", "USDA_FDC");
        cuerpo.put("fuenteId", fdcId);
        cuerpo.put("nombre", nombre);
        cuerpo.put("subgrupoId", subgrupo("Frutas"));
        cuerpo.put("gramosEquivalente", 108.7);
        cuerpo.put("energiaKcal100g", 52);
        cuerpo.put("proteinaG100g", 0.26);
        cuerpo.put("lipidosG100g", 0.17);
        cuerpo.put("hidratosG100g", 13.8);
        return cuerpo;
    }

    private Long idImportado(Sesion sesion, Map<String, Object> cuerpo) throws Exception {
        String respuesta = mockMvc.perform(conJson(post("/api/catalogo/alimentos"), sesion, cuerpo))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return json.readTree(respuesta).get("id").asLong();
    }

    // --- Búsqueda externa

    @Test
    void deberiaBuscarEnUsdaYCachearLaRespuestaEntreConsultorios() throws Exception {
        simularBusquedaDeManzanas();
        Sesion a = api.registrar("Externo cache A");
        Sesion b = api.registrar("Externo cache B");

        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/externo/buscar?fuente=USDA_FDC&q=Apple Raw"), a))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1628))
                .andExpect(jsonPath("$.contenido.length()").value(3))
                .andExpect(jsonPath("$.contenido[1].idExterno").value("1750340"))
                .andExpect(jsonPath("$.contenido[1].energiaKcal100g").value(64.7))
                .andExpect(jsonPath("$.contenido[1].yaImportado").value(false))
                .andExpect(jsonPath("$.atribucion").value("Datos: USDA FoodData Central"));
        // Mismo texto con otras mayúsculas y espacios, desde otro consultorio: sale del caché de 24 h.
        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/externo/buscar?fuente=USDA_FDC&q=  apple   raw "), b))
                .andExpect(status().isOk());

        assertThat(externo.findAll(getRequestedFor(urlPathEqualTo(BUSQUEDA)))).hasSize(1);
    }

    @Test
    void deberiaMarcarComoYaImportadosSoloLosDelPropioConsultorio() throws Exception {
        simularBusquedaDeManzanas();
        Sesion a = api.registrar("Externo marca A");
        Sesion b = api.registrar("Externo marca B");
        idImportado(a, importacionUsda("1750340", "Manzana Fuji"));

        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/externo/buscar?fuente=USDA_FDC&q=apple"), a))
                .andExpect(jsonPath("$.contenido[1].yaImportado").value(true))
                .andExpect(jsonPath("$.contenido[0].yaImportado").value(false));
        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/externo/buscar?fuente=USDA_FDC&q=apple"), b))
                .andExpect(jsonPath("$.contenido[1].yaImportado").value(false));
    }

    @Test
    void deberiaResponder503NuncaUn500CuandoLaFuenteDaLimiteOFalla() throws Exception {
        Sesion sesion = api.registrar("Externo 503");
        externo.stubFor(WireMock.get(urlPathEqualTo(BUSQUEDA)).willReturn(aResponse().withStatus(429)));

        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/externo/buscar?fuente=USDA_FDC&q=429"), sesion))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value(MENSAJE_503));

        externo.stubFor(WireMock.get(urlPathEqualTo(BUSQUEDA)).willReturn(aResponse().withStatus(200).withFixedDelay(3000).withBody("{}")));
        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/externo/buscar?fuente=USDA_FDC&q=lento"), sesion))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value(MENSAJE_503));
    }

    @Test
    void noDeberiaCachearLasFallasDeLaFuente() throws Exception {
        Sesion sesion = api.registrar("Externo sin cache de fallas");
        externo.stubFor(WireMock.get(urlPathEqualTo(BUSQUEDA)).willReturn(aResponse().withStatus(500)));
        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/externo/buscar?fuente=USDA_FDC&q=pera"), sesion))
                .andExpect(status().isServiceUnavailable());

        simularBusquedaDeManzanas();

        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/externo/buscar?fuente=USDA_FDC&q=pera"), sesion))
                .andExpect(status().isOk());
    }

    @Test
    void deberiaValidarLaBusquedaYLaFuente() throws Exception {
        Sesion sesion = api.registrar("Externo validación");

        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/externo/buscar?fuente=USDA_FDC&q=a"), sesion))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/externo/buscar?fuente=OPEN_FOOD_FACTS&q=nutella"), sesion))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/externo/buscar?fuente=SMAE&q=manzana"), sesion))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/externo/buscar?fuente=INVENTADA&q=manzana"), sesion))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/catalogo/externo/buscar?fuente=USDA_FDC&q=manzana")).andExpect(status().isUnauthorized());
        assertThat(externo.getAllServeEvents()).isEmpty();
    }

    @Test
    void deberiaConsultarUnProductoPorCodigoDeBarras() throws Exception {
        Sesion sesion = api.registrar("Externo código");
        externo.stubFor(WireMock.get(urlPathEqualTo("/api/v2/product/3017620422003.json"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody(ServidorExternoSimulado.respuesta("off-producto-nutella.json"))));
        externo.stubFor(WireMock.get(urlPathEqualTo("/api/v2/product/7501055363057.json"))
                .willReturn(aResponse().withStatus(404).withBody(ServidorExternoSimulado.respuesta("off-no-encontrado.json"))));

        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/externo/producto?codigo=3017620422003"), sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Nutella"))
                .andExpect(jsonPath("$.fuente").value("OPEN_FOOD_FACTS"))
                .andExpect(jsonPath("$.hidratosG100g").value(57.5));
        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/externo/producto?codigo=7501055363057"), sesion))
                .andExpect(status().isNotFound());
        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/externo/producto?codigo=abc"), sesion))
                .andExpect(status().isUnprocessableEntity());
    }

    // --- Porción sugerida

    @Test
    void deberiaSugerir108Punto7GramosDeManzanaEnFrutas() throws Exception {
        Sesion sesion = api.registrar("Externo porción");
        Map<String, Object> manzana = Map.of(
                "subgrupoId", subgrupo("Frutas"), "energiaKcal100g", 52, "proteinaG100g", 0.26, "lipidosG100g", 0.17, "hidratosG100g", 13.8);

        mockMvc.perform(conJson(post("/api/catalogo/externo/sugerir-porcion"), sesion, manzana))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gramosSugeridos").value(108.7))
                .andExpect(jsonPath("$.nutrienteReferencia").value("hidratos de carbono"))
                .andExpect(jsonPath("$.aporte.energiaKcal").value(56.5))
                .andExpect(jsonPath("$.seAlejaDelPromedio").value(false))
                .andExpect(jsonPath("$.aviso").doesNotExist());
    }

    @Test
    void deberiaAvisarCuandoElAlimentoSeAlejaDelPromedioDelSubgrupo() throws Exception {
        Sesion sesion = api.registrar("Externo aviso");
        Map<String, Object> cremaDeAvellanas = Map.of(
                "subgrupoId", subgrupo("Frutas"), "energiaKcal100g", 539, "proteinaG100g", 6.3, "lipidosG100g", 30.9, "hidratosG100g", 57.5);

        mockMvc.perform(conJson(post("/api/catalogo/externo/sugerir-porcion"), sesion, cremaDeAvellanas))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seAlejaDelPromedio").value(true))
                .andExpect(jsonPath("$.aviso").value("Este alimento se aleja del promedio del subgrupo; revisa el subgrupo elegido."));
    }

    @Test
    void deberiaEvaluarLosGramosQueEscribioElNutriologoSinCambiarLaSugerencia() throws Exception {
        Sesion sesion = api.registrar("Externo gramos editados");
        Map<String, Object> cuerpo = new HashMap<>(Map.of(
                "subgrupoId", subgrupo("Frutas"), "energiaKcal100g", 52, "hidratosG100g", 13.8));
        cuerpo.put("gramos", 300);

        mockMvc.perform(conJson(post("/api/catalogo/externo/sugerir-porcion"), sesion, cuerpo))
                .andExpect(jsonPath("$.gramosSugeridos").value(108.7))
                .andExpect(jsonPath("$.aporte.energiaKcal").value(156.0))
                .andExpect(jsonPath("$.seAlejaDelPromedio").value(true));
    }

    @Test
    void noDeberiaSugerirCuandoElNutrienteDeReferenciaEsCero() throws Exception {
        Sesion sesion = api.registrar("Externo sin referencia");
        Map<String, Object> aceite = Map.of("subgrupoId", subgrupo("Frutas"), "energiaKcal100g", 884, "lipidosG100g", 100, "hidratosG100g", 0);

        mockMvc.perform(conJson(post("/api/catalogo/externo/sugerir-porcion"), sesion, aceite))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gramosSugeridos").doesNotExist())
                .andExpect(jsonPath("$.aviso").exists());
        mockMvc.perform(conJson(post("/api/catalogo/externo/sugerir-porcion"), sesion, Map.of("subgrupoId", 9999)))
                .andExpect(status().isUnprocessableEntity());
    }

    // --- Importar, editar, borrar

    @Test
    void deberiaImportarUnAlimentoYMostrarloSoloEnSuConsultorio() throws Exception {
        Sesion a = api.registrar("Importar A");
        Sesion b = api.registrar("Importar B");

        String ubicacion = mockMvc.perform(conJson(post("/api/catalogo/alimentos"), a, importacionUsda("1750340", "Manzana Fuji")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.matchesPattern("/api/catalogo/alimentos/\\d+")))
                .andExpect(jsonPath("$.fuente").value("USDA_FDC"))
                .andExpect(jsonPath("$.fuenteId").value("1750340"))
                .andExpect(jsonPath("$.delConsultorio").value(true))
                .andExpect(jsonPath("$.pesoNetoG").value(108.7))
                .andExpect(jsonPath("$.cantidad").value(108.7))
                .andExpect(jsonPath("$.unidad.nombre").value("gramo"))
                .andExpect(jsonPath("$.hidratosG100g").value(13.8))
                .andReturn()
                .getResponse()
                .getHeader("Location");

        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/alimentos?q=Manzana Fuji&fuente=USDA_FDC"), a))
                .andExpect(jsonPath("$.totalElementos").value(1));
        // Sin el filtro, la búsqueda por similitud encontraría la "Manzana" global del SMAE.
        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/alimentos?q=Manzana Fuji&fuente=USDA_FDC"), b))
                .andExpect(jsonPath("$.totalElementos").value(0));
        mockMvc.perform(ClienteApi.conSesion(get(ubicacion), b)).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject(
                        "SELECT consultorio_id FROM alimentos WHERE id = ?", Long.class, Long.valueOf(ubicacion.substring(ubicacion.lastIndexOf('/') + 1))))
                .isEqualTo(a.consultorioId());
    }

    @Test
    void deberiaRegistrarLaImportacionEnLaBitacoraSinDatosPersonales() throws Exception {
        Sesion sesion = api.registrar("Importar bitácora");

        Long id = idImportado(sesion, importacionUsda("169910", "Manzana con cáscara"));

        Integer registros = jdbc.queryForObject(
                "SELECT count(*) FROM bitacora_accesos WHERE accion = 'IMPORTAR_ALIMENTO' AND resultado = 'EXITO' "
                        + "AND consultorio_id = ? AND usuario_id = ? AND recurso = 'ALIMENTO' AND recurso_id = ?",
                Integer.class, sesion.consultorioId(), sesion.usuarioId(), id);
        assertThat(registros).isEqualTo(1);
    }

    @Test
    void deberiaResponder409AlImportarDosVecesElMismoAlimentoYPermitirloEnOtroConsultorio() throws Exception {
        Sesion a = api.registrar("Importar duplicado A");
        Sesion b = api.registrar("Importar duplicado B");
        idImportado(a, importacionUsda("1750341", "Manzana Gala"));

        mockMvc.perform(conJson(post("/api/catalogo/alimentos"), a, importacionUsda("1750341", "Manzana Gala otra vez")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya importaste este alimento."));
        idImportado(b, importacionUsda("1750341", "Manzana Gala"));
    }

    @Test
    void deberiaReactivarUnAlimentoImportadoQueSeHabiaDesactivado() throws Exception {
        Sesion sesion = api.registrar("Importar reactivar");
        Long id = idImportado(sesion, importacionUsda("1750343", "Manzana Honeycrisp"));
        jdbc.update("UPDATE alimentos SET activo = false WHERE id = ?", id);

        mockMvc.perform(conJson(post("/api/catalogo/alimentos"), sesion, importacionUsda("1750343", "Manzana Honeycrisp")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.activo").value(true));
    }

    @Test
    void deberiaCrearUnAlimentoPropioConMedidaCasera() throws Exception {
        Sesion sesion = api.registrar("Propio medida");
        Long pieza = jdbc.queryForObject("SELECT id FROM unidades_medida WHERE nombre = 'pieza'", Long.class);
        Map<String, Object> cuerpo = new HashMap<>();
        cuerpo.put("fuente", "PROPIO");
        cuerpo.put("nombre", "Tamal de rajas");
        cuerpo.put("subgrupoId", subgrupo("Cereales con grasa"));
        cuerpo.put("gramosEquivalente", 40);
        cuerpo.put("medidaCantidad", 0.5);
        cuerpo.put("medidaUnidadId", pieza);

        mockMvc.perform(conJson(post("/api/catalogo/alimentos"), sesion, cuerpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fuente").value("PROPIO"))
                .andExpect(jsonPath("$.fuenteId").doesNotExist())
                .andExpect(jsonPath("$.cantidad").value(0.5))
                .andExpect(jsonPath("$.unidad.nombre").value("pieza"))
                .andExpect(jsonPath("$.pesoNetoG").value(40.0));
    }

    @Test
    void deberiaRechazarImportacionesInvalidas() throws Exception {
        Sesion sesion = api.registrar("Importar inválidos");
        Map<String, Object> sinId = importacionUsda("x", "Sin id");
        sinId.remove("fuenteId");
        Map<String, Object> propioConId = importacionUsda("123", "Propio con id");
        propioConId.put("fuente", "PROPIO");
        Map<String, Object> delSmae = importacionUsda("123", "Falso SMAE");
        delSmae.put("fuente", "SMAE");
        Map<String, Object> subgrupoInexistente = importacionUsda("124", "Subgrupo malo");
        subgrupoInexistente.put("subgrupoId", 9999);
        Map<String, Object> medidaIncompleta = importacionUsda("125", "Medida incompleta");
        medidaIncompleta.put("medidaCantidad", 1);
        Map<String, Object> sinNombre = importacionUsda("126", " ");
        Map<String, Object> gramosCero = importacionUsda("127", "Cero gramos");
        gramosCero.put("gramosEquivalente", 0);
        Map<String, Object> nutrienteAbsurdo = importacionUsda("128", "Mucha grasa");
        nutrienteAbsurdo.put("lipidosG100g", 250);

        for (Map<String, Object> cuerpo : new Map[] {sinId, propioConId, delSmae, subgrupoInexistente, medidaIncompleta}) {
            mockMvc.perform(conJson(post("/api/catalogo/alimentos"), sesion, cuerpo)).andExpect(status().isUnprocessableEntity());
        }
        for (Map<String, Object> cuerpo : new Map[] {sinNombre, gramosCero, nutrienteAbsurdo}) {
            mockMvc.perform(conJson(post("/api/catalogo/alimentos"), sesion, cuerpo)).andExpect(status().isBadRequest());
        }
    }

    @Test
    void deberiaResponder409ConUnNombreRepetidoEnElMismoSubgrupo() throws Exception {
        Sesion sesion = api.registrar("Importar nombre repetido");
        idImportado(sesion, importacionUsda("200001", "Guayaba rosa"));

        mockMvc.perform(conJson(post("/api/catalogo/alimentos"), sesion, importacionUsda("200002", "Guayaba rosa")))
                .andExpect(status().isConflict());
    }

    @Test
    void deberiaEditarSoloLosAlimentosDelPropioConsultorio() throws Exception {
        Sesion a = api.registrar("Editar A");
        Sesion b = api.registrar("Editar B");
        Long id = idImportado(a, importacionUsda("300001", "Papaya importada"));
        Map<String, Object> cambios = importacionUsda("300001", "Papaya picada");
        cambios.put("gramosEquivalente", 150);

        mockMvc.perform(conJson(put("/api/catalogo/alimentos/" + id), a, cambios))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Papaya picada"))
                .andExpect(jsonPath("$.pesoNetoG").value(150.0))
                .andExpect(jsonPath("$.fuente").value("USDA_FDC"))
                .andExpect(jsonPath("$.fuenteId").value("300001"));
        mockMvc.perform(conJson(put("/api/catalogo/alimentos/" + id), b, cambios)).andExpect(status().isNotFound());
        Long idGlobal = jdbc.queryForObject("SELECT id FROM alimentos WHERE nombre = 'Manzana'", Long.class);
        mockMvc.perform(conJson(put("/api/catalogo/alimentos/" + idGlobal), a, cambios)).andExpect(status().isUnprocessableEntity());
        mockMvc.perform(delete("/api/catalogo/alimentos/" + idGlobal).with(request -> request)).andExpect(status().isUnauthorized());
    }

    @Test
    void deberiaBorrarUnAlimentoQueNingunMenuUsaYDeAisladoParaOtroConsultorio() throws Exception {
        Sesion a = api.registrar("Borrar A");
        Sesion b = api.registrar("Borrar B");
        Long id = idImportado(a, importacionUsda("400001", "Mamey"));

        mockMvc.perform(ClienteApi.conSesion(delete("/api/catalogo/alimentos/" + id), b)).andExpect(status().isNotFound());
        mockMvc.perform(ClienteApi.conSesion(delete("/api/catalogo/alimentos/" + id), a)).andExpect(status().isNoContent());
        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/alimentos/" + id), a)).andExpect(status().isNotFound());
        Long idGlobal = jdbc.queryForObject("SELECT id FROM alimentos WHERE nombre = 'Manzana'", Long.class);
        mockMvc.perform(ClienteApi.conSesion(delete("/api/catalogo/alimentos/" + idGlobal), a)).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void deberiaSoloDesactivarUnAlimentoQueYaEstaEnUnMenu() throws Exception {
        Sesion sesion = api.registrar("Borrar en menú");
        Long id = idImportado(sesion, importacionUsda("500001", "Zapote"));
        insertarEnMenuSinPlan(sesion.consultorioId(), id);

        mockMvc.perform(ClienteApi.conSesion(delete("/api/catalogo/alimentos/" + id), sesion)).andExpect(status().isNoContent());

        // Sigue consultable (el menú lo muestra), pero ya no sale en las búsquedas.
        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/alimentos/" + id), sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));
        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/alimentos?q=Zapote"), sesion))
                .andExpect(jsonPath("$.totalElementos").value(0));
        jdbc.update("DELETE FROM menu_alimentos WHERE alimento_id = ?", id);
    }

    /** Inserta una fila de menú sin armar un plan completo: se saltan las llaves foráneas solo en esta conexión. */
    private void insertarEnMenuSinPlan(Long consultorioId, Long alimentoId) {
        jdbc.execute((ConnectionCallback<Void>) conexion -> {
            try (var instruccion = conexion.createStatement()) {
                instruccion.execute("SET session_replication_role = replica");
                instruccion.execute("INSERT INTO menu_alimentos (consultorio_id, plan_id, dia_semana, tiempo_comida, alimento_id, equivalentes) "
                        + "SELECT " + consultorioId + ", 999999, 1, codigo, " + alimentoId + ", 1 FROM tiempos_comida LIMIT 1");
                instruccion.execute("SET session_replication_role = DEFAULT");
            }
            return null;
        });
    }
}
