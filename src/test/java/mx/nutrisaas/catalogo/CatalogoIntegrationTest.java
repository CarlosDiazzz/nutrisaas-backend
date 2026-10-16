package mx.nutrisaas.catalogo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.PruebaDeIntegracion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@PruebaDeIntegracion
class CatalogoIntegrationTest {

    private final MockMvc mockMvc;
    private final CacheManager cacheManager;
    private final ClienteApi api;

    @Autowired
    CatalogoIntegrationTest(MockMvc mockMvc, ObjectMapper json, CacheManager cacheManager) {
        this.mockMvc = mockMvc;
        this.cacheManager = cacheManager;
        this.api = new ClienteApi(mockMvc, json);
    }

    @Test
    void sinJwtDeberiaResponder401EnTodosLosEndpointsDelCatalogo() throws Exception {
        for (String ruta : new String[] {"/grupos", "/alimentos", "/unidades", "/tiempos-comida"}) {
            mockMvc.perform(get("/api/catalogo" + ruta))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        }
    }

    @Test
    void deberiaListar8GruposConSus17SubgruposYElAportePorEquivalente() throws Exception {
        Sesion sesion = api.registrar("Catalogo grupos");

        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/grupos"), sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(8))
                .andExpect(jsonPath("$[0].nombre").value("Verduras"))
                .andExpect(jsonPath("$[2].subgrupos[0].nombre").value("Cereales sin grasa"))
                .andExpect(jsonPath("$[2].subgrupos[0].energiaKcal").value(70.0))
                .andExpect(jsonPath("$[2].subgrupos[0].proteinaG").value(2.0))
                .andExpect(jsonPath("$[2].subgrupos[0].hidratosG").value(15.0))
                .andExpect(jsonPath("$[*].subgrupos.length()").value(org.hamcrest.Matchers.hasItems(1, 2, 4)));
    }

    @Test
    void deberiaOrdenarLosSubgruposDeMenorAMayorAporteDeEnergia() throws Exception {
        Sesion sesion = api.registrar("Catalogo orden");

        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/grupos"), sesion))
                .andExpect(jsonPath("$[4].subgrupos[0].nombre").value("Muy bajo aporte de grasa"))
                .andExpect(jsonPath("$[4].subgrupos[3].nombre").value("Alto aporte de grasa"))
                .andExpect(jsonPath("$[5].subgrupos[0].nombre").value("Leche descremada"))
                .andExpect(jsonPath("$[5].subgrupos[3].nombre").value("Leche con azúcar"));
    }

    @Test
    void deberiaBuscarAlimentosConSubgrupoUnidadYPesos() throws Exception {
        Sesion sesion = api.registrar("Catalogo alimentos");

        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/alimentos?q=tortila"), sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].nombre").value("Tortilla de maíz"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(1.0))
                .andExpect(jsonPath("$.contenido[0].unidad.nombre").value("pieza"))
                .andExpect(jsonPath("$.contenido[0].pesoNetoG").value(30.0))
                .andExpect(jsonPath("$.contenido[0].subgrupo.nombre").value("Cereales sin grasa"))
                .andExpect(jsonPath("$.contenido[0].grupoNombre").value("Cereales y tubérculos"));
    }

    @Test
    void deberiaPaginarDeA20PorDefecto() throws Exception {
        Sesion sesion = api.registrar("Catalogo paginas");

        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/alimentos"), sesion))
                .andExpect(jsonPath("$.tamano").value(20))
                .andExpect(jsonPath("$.contenido.length()").value(20))
                .andExpect(jsonPath("$.totalPaginas").value(2));
        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/alimentos?page=1"), sesion))
                .andExpect(jsonPath("$.contenido.length()").value(18));
    }

    @Test
    void deberiaListarUnidadesYTiemposDeComidaEnOrden() throws Exception {
        Sesion sesion = api.registrar("Catalogo unidades");

        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/unidades"), sesion))
                .andExpect(jsonPath("$.length()").value(7));
        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/tiempos-comida"), sesion))
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].codigo").value("DESAYUNO"))
                .andExpect(jsonPath("$[1].codigo").value("COLACION_MATUTINA"))
                .andExpect(jsonPath("$[4].codigo").value("CENA"));
    }

    @Test
    void noDeberiaPermitirModificarElCatalogo() throws Exception {
        Sesion sesion = api.registrar("Catalogo solo lectura");

        mockMvc.perform(ClienteApi.conSesion(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/catalogo/alimentos"), sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void losCatalogosPequenosDeberianQuedarEnCache() throws Exception {
        Sesion sesion = api.registrar("Catalogo cache");

        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/grupos"), sesion)).andExpect(status().isOk());
        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/unidades"), sesion)).andExpect(status().isOk());
        mockMvc.perform(ClienteApi.conSesion(get("/api/catalogo/tiempos-comida"), sesion)).andExpect(status().isOk());

        assertThat(cacheManager.getCache("catalogo-grupos").get(org.springframework.cache.interceptor.SimpleKey.EMPTY)).isNotNull();
        assertThat(cacheManager.getCache("catalogo-unidades").get(org.springframework.cache.interceptor.SimpleKey.EMPTY)).isNotNull();
        assertThat(cacheManager.getCache("catalogo-tiempos-comida").get(org.springframework.cache.interceptor.SimpleKey.EMPTY)).isNotNull();
    }
}
