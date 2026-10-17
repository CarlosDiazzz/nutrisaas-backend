package mx.nutrisaas.planes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import java.util.Map;
import java.util.stream.Stream;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.PruebaDeIntegracion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.RestController;

/** Todos los endpoints del Sprint 2 exigen sesión de nutriólogo y filtran por el consultorio del JWT. */
@PruebaDeIntegracion
class SeguridadSprint2IntegrationTest {

    private static final String[] PAQUETES_DEL_SPRINT_2 = {"mx.nutrisaas.catalogo", "mx.nutrisaas.calculos", "mx.nutrisaas.planes"};

    private final MockMvc mockMvc;
    private final ApplicationContext contexto;
    private final ClienteApi api;

    @Autowired
    SeguridadSprint2IntegrationTest(MockMvc mockMvc, ObjectMapper json, ApplicationContext contexto) {
        this.mockMvc = mockMvc;
        this.contexto = contexto;
        this.api = new ClienteApi(mockMvc, json);
    }

    private Stream<MockHttpServletRequestBuilder> peticionesSinSesion() {
        String vacio = "{}";
        return Stream.of(
                get("/api/catalogo/grupos"),
                get("/api/catalogo/alimentos"),
                get("/api/catalogo/alimentos/1"),
                get("/api/catalogo/unidades"),
                get("/api/catalogo/tiempos-comida"),
                post("/api/catalogo/alimentos").contentType(MediaType.APPLICATION_JSON).content(vacio),
                put("/api/catalogo/alimentos/1").contentType(MediaType.APPLICATION_JSON).content(vacio),
                delete("/api/catalogo/alimentos/1"),
                get("/api/catalogo/externo/buscar?fuente=USDA_FDC&q=apple"),
                get("/api/catalogo/externo/producto?codigo=3017620422003"),
                post("/api/catalogo/externo/sugerir-porcion").contentType(MediaType.APPLICATION_JSON).content(vacio),
                post("/api/calculos/requerimiento").contentType(MediaType.APPLICATION_JSON).content(vacio),
                get("/api/planes?tipo=PLANTILLA"),
                post("/api/planes/plantillas").contentType(MediaType.APPLICATION_JSON).content(vacio),
                get("/api/planes/1"),
                put("/api/planes/1").contentType(MediaType.APPLICATION_JSON).content(vacio),
                delete("/api/planes/1"),
                get("/api/planes/1/distribucion"),
                put("/api/planes/1/distribucion").contentType(MediaType.APPLICATION_JSON).content(vacio),
                get("/api/planes/1/menu"),
                put("/api/planes/1/menu").contentType(MediaType.APPLICATION_JSON).content(vacio),
                post("/api/planes/1/copiar-dia").contentType(MediaType.APPLICATION_JSON).content(vacio),
                post("/api/planes/1/duplicar").contentType(MediaType.APPLICATION_JSON).content(vacio),
                post("/api/planes/1/activar").contentType(MediaType.APPLICATION_JSON).content(vacio),
                get("/api/planes/1/pdf"),
                get("/api/pacientes/1/planes"),
                post("/api/pacientes/1/planes").contentType(MediaType.APPLICATION_JSON).content(vacio));
    }

    @Test
    void ningunEndpointDelSprint2ResponderiaSinSesion() throws Exception {
        for (MockHttpServletRequestBuilder peticion : (Iterable<MockHttpServletRequestBuilder>) peticionesSinSesion()::iterator) {
            mockMvc.perform(peticion).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void todoControladorDelSprint2DeclaraElRolDelNutriologo() {
        long revisados = contexto.getBeansWithAnnotation(RestController.class).values().stream()
                .map(bean -> org.springframework.aop.support.AopUtils.getTargetClass(bean))
                .filter(clase -> java.util.Arrays.stream(PAQUETES_DEL_SPRINT_2).anyMatch(clase.getPackageName()::startsWith))
                .peek(clase -> {
                    PreAuthorize regla = AnnotatedElementUtils.findMergedAnnotation(clase, PreAuthorize.class);
                    assertThat(regla).as("%s debe tener @PreAuthorize", clase.getSimpleName()).isNotNull();
                    assertThat(regla.value()).as(clase.getSimpleName()).contains("NUTRIOLOGO");
                })
                .count();

        assertThat(revisados).isGreaterThanOrEqualTo(7);
    }

    @Test
    void unPlanDeOtroConsultorioResponde404EnTodosSusEndpoints() throws Exception {
        Sesion a = api.registrar("Seguridad A");
        Sesion b = api.registrar("Seguridad B");
        Long plan = ((Number) JsonPath.read(
                        mockMvc.perform(ClienteApi.conSesion(post("/api/planes/plantillas"), a)
                                        .contentType(MediaType.APPLICATION_JSON).content(api.aJson(Map.of("nombre", "Solo de A"))))
                                .andReturn().getResponse().getContentAsString(),
                        "$.id")).longValue();
        String vacio = "{\"celdas\":[],\"elementos\":[]}";

        Stream.of(
                        get("/api/planes/" + plan),
                        put("/api/planes/" + plan).contentType(MediaType.APPLICATION_JSON)
                                .content("{\"nombre\":\"x\",\"formulaGeb\":\"MIFFLIN_ST_JEOR\",\"factorActividad\":1.5,\"kcalObjetivo\":1600,\"proteinaPct\":20,\"lipidosPct\":30}"),
                        delete("/api/planes/" + plan),
                        get("/api/planes/" + plan + "/distribucion"),
                        put("/api/planes/" + plan + "/distribucion").contentType(MediaType.APPLICATION_JSON).content(vacio),
                        get("/api/planes/" + plan + "/menu"),
                        put("/api/planes/" + plan + "/menu").contentType(MediaType.APPLICATION_JSON).content(vacio),
                        post("/api/planes/" + plan + "/copiar-dia").contentType(MediaType.APPLICATION_JSON).content("{\"origen\":1,\"destinos\":[2]}"),
                        post("/api/planes/" + plan + "/duplicar").contentType(MediaType.APPLICATION_JSON).content("{\"comoPlantilla\":true}"),
                        post("/api/planes/" + plan + "/activar").contentType(MediaType.APPLICATION_JSON).content("{\"desde\":\"2027-03-01\"}"),
                        get("/api/planes/" + plan + "/pdf"))
                .forEach(peticion -> {
                    try {
                        mockMvc.perform(ClienteApi.conSesion(peticion, b)).andExpect(status().isNotFound());
                    } catch (Exception ex) {
                        throw new AssertionError(ex);
                    }
                });
    }
}
