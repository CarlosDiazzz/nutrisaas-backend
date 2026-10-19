package mx.nutrisaas.apppaciente;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.ClientePaciente;
import mx.nutrisaas.support.ClientePaciente.SesionPaciente;
import mx.nutrisaas.support.EnviadorCorreoDePrueba;
import mx.nutrisaas.support.PlanDeAna;
import mx.nutrisaas.support.PruebaDeIntegracion;
import mx.nutrisaas.support.RelojFijoConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Con «hoy» = lunes 15/03/2027 (reloj fijo) y el plan de Ana López Ruiz. */
@PruebaDeIntegracion
@Import(RelojFijoConfig.class)
class PlanMovilIntegrationTest {

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ClienteApi api;
    private final ClientePaciente cliente;
    private final PlanDeAna planDeAna;

    @Autowired
    PlanMovilIntegrationTest(MockMvc mockMvc, ObjectMapper json, JdbcTemplate jdbc, EnviadorCorreoDePrueba correo) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.api = new ClienteApi(mockMvc, json);
        this.cliente = new ClientePaciente(mockMvc, json, correo);
        this.planDeAna = new PlanDeAna(mockMvc, json, jdbc);
    }

    private Long crearAna(Sesion nutriologo) throws Exception {
        Long ana = api.crearPaciente(nutriologo, "Ana", "López", "1995-04-10");
        jdbc.update("INSERT INTO consultas (consultorio_id, paciente_id, nutriologo_id) VALUES (?, ?, ?)",
                nutriologo.consultorioId(), ana, nutriologo.usuarioId());
        Long consulta = jdbc.queryForObject("SELECT max(id) FROM consultas WHERE paciente_id = ?", Long.class, ana);
        jdbc.update("INSERT INTO mediciones (consulta_id, consultorio_id, peso_kg, talla_cm) VALUES (?, ?, 68.5, 162)",
                consulta, nutriologo.consultorioId());
        agregarAlergia(nutriologo, ana, "Lactosa", "INTOLERANCIA");
        agregarAlergia(nutriologo, ana, "Nuez", "ALERGIA");
        return ana;
    }

    private void agregarAlergia(Sesion nutriologo, Long paciente, String sustancia, String tipo) throws Exception {
        mockMvc.perform(ClienteApi.conSesion(post("/api/pacientes/" + paciente + "/alergias"), nutriologo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of("sustancia", sustancia, "tipo", tipo))))
                .andExpect(status().isCreated());
    }

    private ResultActions plan(SesionPaciente sesion) throws Exception {
        return mockMvc.perform(ClientePaciente.conSesion(get("/api/paciente/plan"), sesion));
    }

    @Test
    void anaDeberiaVerSuPlanVigenteConLosSieteDias() throws Exception {
        Sesion nutriologo = api.registrar("Plan móvil Ana");
        Long ana = crearAna(nutriologo);
        planDeAna.crearVigente(nutriologo, ana, "Plan febrero 2027", "2027-03-15", "2027-02-16");
        SesionPaciente sesion = cliente.activar(nutriologo, ana);

        plan(sesion)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan.nombre").value("Plan febrero 2027"))
                .andExpect(jsonPath("$.plan.kcalObjetivo").value(1600.0))
                .andExpect(jsonPath("$.plan.proteinaPct").value(20.0))
                .andExpect(jsonPath("$.plan.lipidosPct").value(30.0))
                .andExpect(jsonPath("$.plan.hidratosPct").value(50.0))
                .andExpect(jsonPath("$.plan.vigenteDesde").value("2027-02-16"))
                .andExpect(jsonPath("$.plan.dias.length()").value(7))
                .andExpect(jsonPath("$.plan.dias[0].diaSemana").value(1))
                .andExpect(jsonPath("$.plan.dias[6].diaSemana").value(7));
    }

    @Test
    void elLunesDeberiaTraerLosTiemposConKcalPorcionesYAvisosDeAlergias() throws Exception {
        Sesion nutriologo = api.registrar("Plan móvil lunes");
        Long ana = crearAna(nutriologo);
        planDeAna.crearVigente(nutriologo, ana, "Plan febrero 2027", "2027-03-15", "2027-02-16");
        SesionPaciente sesion = cliente.activar(nutriologo, ana);

        plan(sesion)
                .andExpect(jsonPath("$.plan.dias[0].tiempos.length()").value(2))
                .andExpect(jsonPath("$.plan.dias[0].tiempos[0].tiempoComida").value("DESAYUNO"))
                .andExpect(jsonPath("$.plan.dias[0].tiempos[0].nombre").value("Desayuno"))
                .andExpect(jsonPath("$.plan.dias[0].tiempos[0].kcal").value(440.0))
                .andExpect(jsonPath("$.plan.dias[0].tiempos[0].alimentos.length()").value(4))
                // Porciones ya multiplicadas por los equivalentes: 2 equivalentes de tortilla = 2 piezas.
                .andExpect(jsonPath("$.plan.dias[0].tiempos[0].alimentos[?(@.nombre == 'Tortilla de maíz')].porcion").value("2 piezas"))
                // La leche trae el aviso de intolerancia a la lactosa y las almendras el de alergia a la nuez.
                .andExpect(jsonPath("$.plan.dias[0].tiempos[0].alimentos[?(@.nombre == 'Leche descremada')].avisos[0].sustancia").value("Lactosa"))
                .andExpect(jsonPath("$.plan.dias[0].tiempos[0].alimentos[?(@.nombre == 'Leche descremada')].avisos[0].tipo").value("INTOLERANCIA"))
                .andExpect(jsonPath("$.plan.dias[0].tiempos[0].alimentos[?(@.nombre == 'Huevo entero')].avisos.length()").value(0))
                .andExpect(jsonPath("$.plan.dias[0].tiempos[1].tiempoComida").value("COLACION_MATUTINA"))
                .andExpect(jsonPath("$.plan.dias[0].tiempos[1].kcal").value(130.0))
                .andExpect(jsonPath("$.plan.dias[0].tiempos[1].alimentos[?(@.nombre == 'Almendras')].avisos[0].sustancia").value("Nuez"))
                .andExpect(jsonPath("$.plan.dias[0].tiempos[1].alimentos[?(@.nombre == 'Almendras')].avisos[0].tipo").value("ALERGIA"))
                .andExpect(jsonPath("$.plan.dias[0].tiempos[1].alimentos[?(@.nombre == 'Manzana')].avisos.length()").value(0));
    }

    @Test
    void unDiaSinAlimentosDeberiaTraerSuListaDeTiemposVacia() throws Exception {
        Sesion nutriologo = api.registrar("Plan móvil día vacío");
        Long ana = crearAna(nutriologo);
        planDeAna.crearVigente(nutriologo, ana, "Plan febrero 2027", "2027-03-15", "2027-02-16");
        SesionPaciente sesion = cliente.activar(nutriologo, ana);

        plan(sesion)
                .andExpect(jsonPath("$.plan.dias[2].diaSemana").value(3))
                .andExpect(jsonPath("$.plan.dias[2].tiempos.length()").value(0))
                // El martes solo tiene la comida.
                .andExpect(jsonPath("$.plan.dias[1].tiempos.length()").value(1))
                .andExpect(jsonPath("$.plan.dias[1].tiempos[0].tiempoComida").value("COMIDA"))
                .andExpect(jsonPath("$.plan.dias[1].tiempos[0].kcal").value(550.0));
    }

    @Test
    void losEquivalentesDeberianAgruparsePorTiempoDeComidaEnElOrdenDelCatalogo() throws Exception {
        Sesion nutriologo = api.registrar("Plan móvil equivalentes");
        Long ana = crearAna(nutriologo);
        planDeAna.crearVigente(nutriologo, ana, "Plan febrero 2027", "2027-03-15", "2027-02-16");
        SesionPaciente sesion = cliente.activar(nutriologo, ana);

        plan(sesion)
                .andExpect(jsonPath("$.plan.equivalentes.length()").value(5))
                .andExpect(jsonPath("$.plan.equivalentes[0].tiempoComida").value("DESAYUNO"))
                .andExpect(jsonPath("$.plan.equivalentes[0].kcal").value(440.0))
                .andExpect(jsonPath("$.plan.equivalentes[0].subgrupos[0].subgrupo").value("Verduras"))
                .andExpect(jsonPath("$.plan.equivalentes[0].subgrupos[0].equivalentes").value(1.0))
                .andExpect(jsonPath("$.plan.equivalentes[0].subgrupos[?(@.subgrupo == 'Cereales sin grasa')].equivalentes").value(2.0))
                .andExpect(jsonPath("$.plan.equivalentes[0].subgrupos[?(@.subgrupo == 'Cereales sin grasa')].grupo").value("Cereales y tubérculos"))
                // La colación matutina solo tiene fruta y aceites con proteína; las celdas en 0 no aparecen.
                .andExpect(jsonPath("$.plan.equivalentes[1].tiempoComida").value("COLACION_MATUTINA"))
                .andExpect(jsonPath("$.plan.equivalentes[1].subgrupos.length()").value(2))
                .andExpect(jsonPath("$.plan.equivalentes[3].tiempoComida").value("COLACION_VESPERTINA"))
                .andExpect(jsonPath("$.plan.equivalentes[3].kcal").value(117.5));
    }

    @Test
    void unBorradorUnPlanFuturoYUnoFinalizadoNoDeberianMostrarse() throws Exception {
        Sesion nutriologo = api.registrar("Plan móvil no vigentes");
        Long ana = crearAna(nutriologo);
        SesionPaciente sesion = cliente.activar(nutriologo, ana);

        Long borrador = planDeAna.crearBorrador(nutriologo, ana, "Borrador");
        plan(sesion).andExpect(status().isOk()).andExpect(jsonPath("$.plan").doesNotExist());

        mockMvc.perform(ClienteApi.conSesion(post("/api/planes/" + borrador + "/activar"), nutriologo)
                .contentType(MediaType.APPLICATION_JSON).content(api.aJson(Map.of("desde", "2027-03-16")))).andExpect(status().isOk());
        plan(sesion).andExpect(jsonPath("$.plan").doesNotExist());

        jdbc.update("UPDATE planes_alimentacion SET vigente_desde = '2027-02-01', vigente_hasta = '2027-03-14' WHERE id = ?", borrador);
        plan(sesion).andExpect(jsonPath("$.plan").doesNotExist());

        jdbc.update("UPDATE planes_alimentacion SET vigente_hasta = '2027-03-15' WHERE id = ?", borrador);
        plan(sesion).andExpect(jsonPath("$.plan.nombre").value("Borrador"));
    }

    @Test
    void unaPlantillaNuncaDeberiaMostrarseComoPlanDeUnPaciente() throws Exception {
        Sesion nutriologo = api.registrar("Plan móvil plantilla");
        Long ana = crearAna(nutriologo);
        mockMvc.perform(ClienteApi.conSesion(post("/api/planes/plantillas"), nutriologo)
                .contentType(MediaType.APPLICATION_JSON).content(api.aJson(Map.of("nombre", "Plantilla de 1,600 kcal"))))
                .andExpect(status().isCreated());
        SesionPaciente sesion = cliente.activar(nutriologo, ana);

        plan(sesion).andExpect(jsonPath("$.plan").doesNotExist());
    }

    @Test
    void unPacienteNoDeberiaVerElPlanDeOtro() throws Exception {
        Sesion nutriologo = api.registrar("Plan móvil aislamiento");
        Long ana = crearAna(nutriologo);
        Long jorge = api.crearPaciente(nutriologo, "Jorge", "Santiago", "1990-05-20");
        planDeAna.crearVigente(nutriologo, ana, "Plan de Ana", "2027-03-15", "2027-02-16");
        SesionPaciente deAna = cliente.activar(nutriologo, ana);
        SesionPaciente deJorge = cliente.activar(nutriologo, jorge);

        plan(deAna).andExpect(jsonPath("$.plan.nombre").value("Plan de Ana"));
        plan(deJorge).andExpect(status().isOk()).andExpect(jsonPath("$.plan").doesNotExist());
        // El plan no se puede pedir por id: no existe esa ruta para el paciente.
        mockMvc.perform(ClientePaciente.conSesion(get("/api/paciente/plan/1"), deJorge)).andExpect(status().isNotFound());
    }

    @Test
    void unPacienteDeOtroConsultorioNuncaDeberiaVerPlanesAjenos() throws Exception {
        Sesion a = api.registrar("Plan móvil consultorio A");
        Sesion b = api.registrar("Plan móvil consultorio B");
        Long anaDeA = crearAna(a);
        Long paciente = api.crearPaciente(b, "Marta", "Pérez", "1988-01-01");
        planDeAna.crearVigente(a, anaDeA, "Plan de A", "2027-03-15", "2027-02-16");
        SesionPaciente deB = cliente.activar(b, paciente);

        plan(deB).andExpect(jsonPath("$.plan").doesNotExist());
    }

    @Test
    void elNutriologoYLaFaltaDeSesionNoDeberianEntrarAlPlanMovil() throws Exception {
        Sesion nutriologo = api.registrar("Plan móvil seguridad");

        mockMvc.perform(ClienteApi.conSesion(get("/api/paciente/plan"), nutriologo)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/paciente/plan")).andExpect(status().isUnauthorized());
    }

    @Test
    void unPacienteDadoDeBajaPierdeElAccesoAlPlan() throws Exception {
        Sesion nutriologo = api.registrar("Plan móvil baja");
        Long ana = crearAna(nutriologo);
        SesionPaciente sesion = cliente.activar(nutriologo, ana);
        mockMvc.perform(ClienteApi.conSesion(delete("/api/pacientes/" + ana), nutriologo)).andExpect(status().isNoContent());

        plan(sesion).andExpect(status().isForbidden());
    }
}
