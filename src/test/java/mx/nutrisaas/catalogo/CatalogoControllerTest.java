package mx.nutrisaas.catalogo;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import mx.nutrisaas.catalogo.controller.CatalogoController;
import mx.nutrisaas.catalogo.dto.AlimentoResponse;
import mx.nutrisaas.catalogo.dto.GrupoResponse;
import mx.nutrisaas.catalogo.dto.SubgrupoResponse;
import mx.nutrisaas.catalogo.dto.TiempoComidaResponse;
import mx.nutrisaas.catalogo.dto.UnidadResponse;
import mx.nutrisaas.catalogo.service.CatalogoService;
import mx.nutrisaas.shared.dto.PaginaResponse;
import mx.nutrisaas.shared.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(CatalogoController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class CatalogoControllerTest {

    private static final SubgrupoResponse CEREALES_SIN_GRASA = new SubgrupoResponse(
            (short) 3, (short) 3, "Cereales sin grasa", new BigDecimal("70.0"), new BigDecimal("2.0"),
            new BigDecimal("0.0"), new BigDecimal("15.0"));

    private final MockMvc mockMvc;

    @MockitoBean
    private CatalogoService servicio;

    @Autowired
    CatalogoControllerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void deberiaListarLosGruposConSusSubgrupos() throws Exception {
        when(servicio.listarGrupos())
                .thenReturn(List.of(new GrupoResponse((short) 3, "Cereales y tubérculos", (short) 3, List.of(CEREALES_SIN_GRASA))));

        mockMvc.perform(get("/api/catalogo/grupos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Cereales y tubérculos"))
                .andExpect(jsonPath("$[0].subgrupos[0].energiaKcal").value(70.0))
                .andExpect(jsonPath("$[0].subgrupos[0].hidratosG").value(15.0));
    }

    @Test
    void deberiaBuscarAlimentosConLosFiltrosYLaPaginacionPorDefecto() throws Exception {
        AlimentoResponse tortilla = new AlimentoResponse(
                1L, "Tortilla de maíz", new BigDecimal("1.00"), new UnidadResponse((short) 1, "pieza", "pza"),
                new BigDecimal("30.0"), new BigDecimal("30.0"), CEREALES_SIN_GRASA, "Cereales y tubérculos");
        when(servicio.buscarAlimentos(any(), any(), any(), eq(0), eq(20)))
                .thenReturn(new PaginaResponse<>(List.of(tortilla), 0, 20, 1, 1));

        mockMvc.perform(get("/api/catalogo/alimentos").param("q", "tortila").param("grupoId", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].nombre").value("Tortilla de maíz"))
                .andExpect(jsonPath("$.contenido[0].unidad.nombre").value("pieza"))
                .andExpect(jsonPath("$.contenido[0].subgrupo.nombre").value("Cereales sin grasa"))
                .andExpect(jsonPath("$.totalElementos").value(1));

        verify(servicio).buscarAlimentos("tortila", 3L, null, 0, 20);
    }

    @Test
    void sinParametrosDeberiaBuscarSinTextoNiFiltros() throws Exception {
        when(servicio.buscarAlimentos(any(), any(), any(), eq(0), eq(20)))
                .thenReturn(new PaginaResponse<>(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/catalogo/alimentos")).andExpect(status().isOk());

        verify(servicio).buscarAlimentos("", null, null, 0, 20);
    }

    @Test
    void deberiaResponder400CuandoElTamanoOLaPaginaSonInvalidos() throws Exception {
        mockMvc.perform(get("/api/catalogo/alimentos").param("size", "500")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/catalogo/alimentos").param("size", "0")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/catalogo/alimentos").param("page", "-1")).andExpect(status().isBadRequest());
    }

    @Test
    void deberiaListarUnidadesYTiemposDeComida() throws Exception {
        when(servicio.listarUnidades()).thenReturn(List.of(new UnidadResponse((short) 1, "pieza", "pza")));
        when(servicio.listarTiemposComida()).thenReturn(List.of(new TiempoComidaResponse("DESAYUNO", "Desayuno", (short) 1)));

        mockMvc.perform(get("/api/catalogo/unidades")).andExpect(jsonPath("$[0].abreviatura").value("pza"));
        mockMvc.perform(get("/api/catalogo/tiempos-comida")).andExpect(jsonPath("$[0].codigo").value("DESAYUNO"));
        verify(servicio, org.mockito.Mockito.never()).buscarAlimentos(any(), isNull(), isNull(), eq(0), eq(20));
    }
}
