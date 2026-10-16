package mx.nutrisaas.catalogo;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import mx.nutrisaas.catalogo.controller.CatalogoExternoController;
import mx.nutrisaas.catalogo.domain.FuenteAlimento;
import mx.nutrisaas.catalogo.dto.AlimentoExternoResponse;
import mx.nutrisaas.catalogo.dto.BusquedaExternaResponse;
import mx.nutrisaas.catalogo.dto.PorcionSugeridaResponse;
import mx.nutrisaas.catalogo.dto.SugerirPorcionRequest;
import mx.nutrisaas.catalogo.service.CatalogoExternoService;
import mx.nutrisaas.shared.exception.GlobalExceptionHandler;
import mx.nutrisaas.shared.exception.ServicioExternoNoDisponibleException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(CatalogoExternoController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class CatalogoExternoControllerTest {

    private final MockMvc mockMvc;

    @MockitoBean
    private CatalogoExternoService servicio;

    @Autowired
    CatalogoExternoControllerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void deberiaBuscarEnLaFuenteIndicada() throws Exception {
        AlimentoExternoResponse fuji = new AlimentoExternoResponse(
                FuenteAlimento.USDA_FDC, "1750340", "Apples, fuji", null, new BigDecimal("64.7"), null, null, new BigDecimal("15.7"), false);
        when(servicio.buscar(FuenteAlimento.USDA_FDC, "apple", 0))
                .thenReturn(new BusquedaExternaResponse(List.of(fuji), 0, 1, 1, "Datos: USDA FoodData Central"));

        mockMvc.perform(get("/api/catalogo/externo/buscar").param("fuente", "USDA_FDC").param("q", "apple"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].idExterno").value("1750340"))
                .andExpect(jsonPath("$.atribucion").value("Datos: USDA FoodData Central"));
    }

    @Test
    void deberiaResponder400SinFuenteOConUnaPaginaNegativa() throws Exception {
        mockMvc.perform(get("/api/catalogo/externo/buscar").param("q", "apple")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/catalogo/externo/buscar").param("fuente", "USDA_FDC").param("q", "apple").param("page", "-1"))
                .andExpect(status().isBadRequest());
        verify(servicio, never()).buscar(any(), any(), org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void deberiaResponder503ConElMensajeEstandarCuandoLaFuenteNoEstaDisponible() throws Exception {
        when(servicio.buscar(any(), any(), org.mockito.ArgumentMatchers.anyInt()))
                .thenThrow(new ServicioExternoNoDisponibleException());

        mockMvc.perform(get("/api/catalogo/externo/buscar").param("fuente", "USDA_FDC").param("q", "apple"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("La base de alimentos externa no está disponible; intenta más tarde."));
    }

    @Test
    void deberiaConsultarUnProductoPorCodigo() throws Exception {
        when(servicio.obtenerProducto("3017620422003")).thenReturn(new AlimentoExternoResponse(
                FuenteAlimento.OPEN_FOOD_FACTS, "3017620422003", "Nutella", "Ferrero", new BigDecimal("539"), null, null, null, false));

        mockMvc.perform(get("/api/catalogo/externo/producto").param("codigo", "3017620422003"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Nutella"));
    }

    @Test
    void deberiaSugerirLaPorcionYValidarElCuerpo() throws Exception {
        when(servicio.sugerirPorcion(any(SugerirPorcionRequest.class)))
                .thenReturn(new PorcionSugeridaResponse(new BigDecimal("108.7"), "hidratos de carbono", null, null, false, null));

        mockMvc.perform(post("/api/catalogo/externo/sugerir-porcion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subgrupoId\":6,\"hidratosG100g\":13.8}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gramosSugeridos").value(108.7));
        mockMvc.perform(post("/api/catalogo/externo/sugerir-porcion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"hidratosG100g\":13.8}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/catalogo/externo/sugerir-porcion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subgrupoId\":6,\"hidratosG100g\":-1}"))
                .andExpect(status().isBadRequest());
    }
}
