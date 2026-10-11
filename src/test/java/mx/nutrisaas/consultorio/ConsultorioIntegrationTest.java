package mx.nutrisaas.consultorio;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import mx.nutrisaas.support.ClienteApi;
import mx.nutrisaas.support.ClienteApi.Sesion;
import mx.nutrisaas.support.PruebaDeIntegracion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@PruebaDeIntegracion
class ConsultorioIntegrationTest {

    private final MockMvc mockMvc;
    private final ClienteApi api;

    @Autowired
    ConsultorioIntegrationTest(MockMvc mockMvc, ObjectMapper json) {
        this.mockMvc = mockMvc;
        this.api = new ClienteApi(mockMvc, json);
    }

    @Test
    void deberiaActualizarLosDatosDelConsultorio() throws Exception {
        Sesion sesion = api.registrar("Antes");

        mockMvc.perform(ClienteApi.conSesion(put("/api/consultorio"), sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of(
                                "nombre", "Después",
                                "telefono", "9511234567",
                                "direccion", "Av. Universidad 100",
                                "zonaHoraria", "America/Mazatlan"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Después"))
                .andExpect(jsonPath("$.zonaHoraria").value("America/Mazatlan"));

        mockMvc.perform(ClienteApi.conSesion(get("/api/consultorio"), sesion))
                .andExpect(jsonPath("$.telefono").value("9511234567"));
    }

    @Test
    void deberiaResponder400CuandoElTelefonoOLaZonaHorariaSonInvalidos() throws Exception {
        Sesion sesion = api.registrar("Validaciones");

        mockMvc.perform(ClienteApi.conSesion(put("/api/consultorio"), sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of("nombre", "X", "telefono", "123", "zonaHoraria", "Marte/Olimpo"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.length()").value(2));
    }

    @Test
    void noDeberiaModificarElConsultorioDeOtroAunqueSePidaPorId() throws Exception {
        Sesion a = api.registrar("Consultorio A");
        Sesion b = api.registrar("Consultorio B");

        mockMvc.perform(ClienteApi.conSesion(put("/api/consultorio"), a)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(api.aJson(Map.of("id", b.consultorioId(), "nombre", "A editado", "zonaHoraria", "America/Mexico_City"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(a.consultorioId()));

        mockMvc.perform(ClienteApi.conSesion(get("/api/consultorio"), b)).andExpect(jsonPath("$.nombre").value("Consultorio B"));
    }

    @Test
    void deberiaReemplazarLaListaCompletaDeHorarios() throws Exception {
        Sesion sesion = api.registrar("Horarios");
        reemplazarHorarios(sesion, List.of(bloque(1, "09:00", "14:00"), bloque(1, "16:00", "19:00"), bloque(3, "09:00", "14:00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        reemplazarHorarios(sesion, List.of(bloque(2, "10:00", "12:00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].diaSemana").value(2))
                .andExpect(jsonPath("$[0].horaInicio").value("10:00:00"));

        mockMvc.perform(ClienteApi.conSesion(get("/api/consultorio/horarios"), sesion))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void deberiaResponder409CuandoDosBloquesDelMismoDiaSeTraslapan() throws Exception {
        Sesion sesion = api.registrar("Traslape");
        reemplazarHorarios(sesion, List.of(bloque(1, "09:00", "12:00")));

        reemplazarHorarios(sesion, List.of(bloque(1, "09:00", "13:00"), bloque(1, "12:00", "15:00")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Hay bloques de horario que se traslapan el mismo día."));

        // La transacción no deja la lista a medias: se conserva la anterior.
        mockMvc.perform(ClienteApi.conSesion(get("/api/consultorio/horarios"), sesion))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].horaFin").value("12:00:00"));
    }

    @Test
    void deberiaPermitirBloquesContiguosYDelMismoHorarioEnDiasDistintos() throws Exception {
        Sesion sesion = api.registrar("Contiguos");

        reemplazarHorarios(sesion, List.of(bloque(1, "09:00", "12:00"), bloque(1, "12:00", "15:00"), bloque(2, "09:00", "12:00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void deberiaResponder422CuandoLaHoraDeFinNoEsPosteriorALaDeInicio() throws Exception {
        Sesion sesion = api.registrar("Horas invertidas");

        reemplazarHorarios(sesion, List.of(bloque(1, "14:00", "09:00"))).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void deberiaResponder400CuandoElDiaDeLaSemanaNoEstaEntre1Y7() throws Exception {
        Sesion sesion = api.registrar("Dia invalido");

        reemplazarHorarios(sesion, List.of(bloque(8, "09:00", "10:00"))).andExpect(status().isBadRequest());
    }

    @Test
    void noDeberiaAfectarLosHorariosDeOtroConsultorio() throws Exception {
        Sesion a = api.registrar("Horarios A");
        Sesion b = api.registrar("Horarios B");
        reemplazarHorarios(b, List.of(bloque(5, "08:00", "10:00")));

        reemplazarHorarios(a, List.of(bloque(1, "09:00", "10:00")));

        mockMvc.perform(ClienteApi.conSesion(get("/api/consultorio/horarios"), b))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].diaSemana").value(5));
    }

    private org.springframework.test.web.servlet.ResultActions reemplazarHorarios(Sesion sesion, List<Map<String, Object>> bloques)
            throws Exception {
        return mockMvc.perform(ClienteApi.conSesion(put("/api/consultorio/horarios"), sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(api.aJson(bloques)));
    }

    private static Map<String, Object> bloque(int dia, String inicio, String fin) {
        return Map.of("diaSemana", dia, "horaInicio", inicio, "horaFin", fin);
    }
}
