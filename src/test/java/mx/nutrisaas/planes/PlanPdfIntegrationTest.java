package mx.nutrisaas.planes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.PruebaDeIntegracion;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** PDF del plan de Ana López Ruiz (HU-21). */
@PruebaDeIntegracion
class PlanPdfIntegrationTest {

    private static final ZoneId ZONA = ZoneId.of("America/Mexico_City");

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;

    @Autowired
    PlanPdfIntegrationTest(MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
    }

    private ResultActions enviar(MockHttpServletRequestBuilder peticion, Sesion sesion, Object cuerpo) throws Exception {
        return mockMvc.perform(ClienteApi.conSesion(peticion, sesion).contentType(MediaType.APPLICATION_JSON).content(api.aJson(cuerpo)));
    }

    private short subgrupo(String nombre) {
        return jdbc.queryForObject("SELECT id FROM subgrupos_alimento WHERE nombre = ?", Short.class, nombre);
    }

    private Long alimento(String nombre) {
        return jdbc.queryForObject("SELECT id FROM alimentos WHERE nombre = ? AND consultorio_id IS NULL", Long.class, nombre);
    }

    /** Ana López Ruiz con su plan: 1,600 kcal, la distribución de la pantalla y un menú el lunes y el miércoles. */
    private Long planDeAna(Sesion sesion) throws Exception {
        String cuerpo = enviar(post("/api/pacientes"), sesion, Map.of(
                        "nombre", "Ana", "primerApellido", "López", "segundoApellido", "Ruiz",
                        "fechaNacimiento", LocalDate.now().minusYears(31).minusMonths(2).toString(),
                        "sexo", "F", "consentimiento", true))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Long ana = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
        jdbc.update("UPDATE expedientes SET nivel_actividad = 'SEDENTARIO' WHERE paciente_id = ?", ana);
        enviar(post("/api/pacientes/" + ana + "/consultas"), sesion, Map.of("pesoKg", 68.5, "tallaCm", 162.0)).andExpect(status().isCreated());
        cuerpo = enviar(post("/api/pacientes/" + ana + "/planes"), sesion, Map.of("nombre", "Plan febrero 2027"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Long plan = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
        enviar(put("/api/planes/" + plan), sesion, Map.of("nombre", "Plan febrero 2027", "formulaGeb", "MIFFLIN_ST_JEOR",
                "factorActividad", 1.55, "kcalObjetivo", 1600, "proteinaPct", 20, "lipidosPct", 30)).andExpect(status().isOk());

        String[] tiempos = {"DESAYUNO", "COLACION_MATUTINA", "COMIDA", "COLACION_VESPERTINA", "CENA"};
        Object[][] filas = {
            {"Verduras", 1, 0, 2, 0, 1}, {"Frutas", 1, 1, 0, 0, 0}, {"Cereales sin grasa", 2, 0, 3, 0, 2},
            {"Leguminosas", 0, 0, 1, 0, 0}, {"Muy bajo aporte de grasa", 0, 0, 2, 0, 1},
            {"Moderado aporte de grasa", 1, 0, 0, 0, 1}, {"Leche descremada", 1, 0, 0, 0.5, 0},
            {"Aceites y grasas sin proteína", 1, 0, 2, 0, 2}, {"Aceites y grasas con proteína", 0, 1, 0, 1, 0}
        };
        List<Map<String, Object>> celdas = new ArrayList<>();
        for (Object[] fila : filas) {
            for (int i = 0; i < tiempos.length; i++) {
                celdas.add(Map.of("tiempoComida", tiempos[i], "subgrupoId", subgrupo((String) fila[0]),
                        "equivalentes", ((Number) fila[i + 1]).doubleValue()));
            }
        }
        enviar(put("/api/planes/" + plan + "/distribucion"), sesion, Map.of("celdas", celdas)).andExpect(status().isOk());
        enviar(put("/api/planes/" + plan + "/menu"), sesion, Map.of("elementos", List.of(
                        Map.of("diaSemana", 1, "tiempoComida", "DESAYUNO", "alimentoId", alimento("Huevo entero"), "equivalentes", 1),
                        Map.of("diaSemana", 1, "tiempoComida", "DESAYUNO", "alimentoId", alimento("Tortilla de maíz"), "equivalentes", 2),
                        Map.of("diaSemana", 1, "tiempoComida", "COMIDA", "alimentoId", alimento("Pechuga de pollo sin piel"), "equivalentes", 2),
                        Map.of("diaSemana", 1, "tiempoComida", "COMIDA", "alimentoId", alimento("Frijoles cocidos"), "equivalentes", 1),
                        Map.of("diaSemana", 3, "tiempoComida", "CENA", "alimentoId", alimento("Atún en agua"), "equivalentes", 1))))
                .andExpect(status().isOk());
        return plan;
    }

    private static String texto(byte[] pdf) throws Exception {
        try (PDDocument documento = PDDocument.load(pdf)) {
            return new PDFTextStripper().getText(documento).replaceAll("\\s+", " ");
        }
    }

    @Test
    void deberiaGenerarElPdfDeAnaConSusDatos() throws Exception {
        Sesion sesion = api.registrar("Consultorio NutriSalud");
        Long plan = planDeAna(sesion);

        byte[] pdf = mockMvc.perform(ClienteApi.conSesion(get("/api/planes/" + plan + "/pdf"), sesion))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"plan-lopez-" + LocalDate.now(ZONA) + ".pdf\""))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        String contenido = texto(pdf);
        assertThat(contenido)
                .contains("Ana López Ruiz")
                .contains("1,600 kcal")
                .contains("P 20 %")
                .contains("L 30 %")
                .contains("HC 50 %")
                .contains("Desayuno")
                .contains("Col. mat.")
                .contains("Consultorio NutriSalud")
                .contains("Plan de alimentación")
                .contains("Equivalentes")
                .contains("AOA muy bajo aporte de grasa")
                .contains("Leche descremada 1 – – 0.5 – 1.5")
                .contains("Los alimentos de un mismo grupo pueden intercambiarse respetando el número de equivalentes.")
                .contains("Página 1 de 1");
        // Cantidades multiplicadas y fracciones legibles; fecha en español.
        assertThat(contenido)
                .contains("tortilla de maíz (2 piezas)")
                .contains("pechuga de pollo sin piel (60 g)")
                .contains("frijoles cocidos (½ taza)")
                .containsPattern("\\d{1,2} de [a-záéíóú]+ de \\d{4}");
        // Solo los días con alimentos: lunes y miércoles.
        assertThat(contenido).contains("Menú del lunes").contains("Menú del miércoles").doesNotContain("Menú del martes");
        // Un plan sin cédula no imprime «Céd. prof.».
        assertThat(contenido).doesNotContain("Céd. prof.");

        // Para revisarlo a ojo: la primera página queda en la carpeta indicada, si se pide.
        String destino = System.getProperty("pdf.salida");
        if (destino != null) {
            Files.write(Path.of(destino, "plan-ana.pdf"), pdf);
        }
    }

    @Test
    void deberiaImprimirLaCedulaDelNutriologo() throws Exception {
        Sesion sesion = api.registrar("Consultorio con cédula");
        jdbc.update("UPDATE nutriologos SET cedula_profesional = '12345678' WHERE usuario_id = ?", sesion.usuarioId());
        Long plan = planDeAna(sesion);

        byte[] pdf = mockMvc.perform(ClienteApi.conSesion(get("/api/planes/" + plan + "/pdf"), sesion))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();

        assertThat(texto(pdf)).contains("Laura Méndez").contains("Céd. prof. 12345678");
    }

    @Test
    void unaPlantillaSeImprimeSinPaciente() throws Exception {
        Sesion sesion = api.registrar("Consultorio plantillas pdf");
        String cuerpo = enviar(post("/api/planes/plantillas"), sesion, Map.of("nombre", "Reducción 1,600 kcal"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Long plantilla = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();

        byte[] pdf = mockMvc.perform(ClienteApi.conSesion(get("/api/planes/" + plantilla + "/pdf"), sesion))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"plan-reduccion-1-600-kcal-" + LocalDate.now(ZONA) + ".pdf\""))
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(texto(pdf)).contains("Plantilla: Reducción 1,600 kcal").contains("2,000 kcal");
    }

    @Test
    void deberiaRegistrarLaDescargaEnLaBitacora() throws Exception {
        Sesion sesion = api.registrar("Consultorio bitácora pdf");
        Long plan = planDeAna(sesion);

        mockMvc.perform(ClienteApi.conSesion(get("/api/planes/" + plan + "/pdf"), sesion)).andExpect(status().isOk());

        Integer filas = jdbc.queryForObject(
                "SELECT count(*) FROM bitacora_accesos WHERE accion = 'DESCARGAR_PLAN_PDF' AND recurso = 'PLAN' AND recurso_id = ? "
                        + "AND consultorio_id = ? AND usuario_id = ? AND resultado = 'EXITO'",
                Integer.class, plan, sesion.consultorioId(), sesion.usuarioId());
        assertThat(filas).isEqualTo(1);
    }

    @Test
    void unPlanDeOtroConsultorioResponde404YSinSesion401() throws Exception {
        Sesion a = api.registrar("Consultorio pdf A");
        Sesion b = api.registrar("Consultorio pdf B");
        Long plan = planDeAna(a);

        mockMvc.perform(ClienteApi.conSesion(get("/api/planes/" + plan + "/pdf"), b)).andExpect(status().isNotFound());
        mockMvc.perform(ClienteApi.conSesion(get("/api/planes/99999999/pdf"), a)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/planes/" + plan + "/pdf")).andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM bitacora_accesos WHERE accion = 'DESCARGAR_PLAN_PDF' AND consultorio_id = ?",
                Integer.class, b.consultorioId())).isZero();
    }
}
