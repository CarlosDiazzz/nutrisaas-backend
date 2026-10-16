package mx.nutrisaas.catalogo.externo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import mx.nutrisaas.catalogo.domain.FuenteAlimento;
import mx.nutrisaas.shared.exception.ServicioExternoNoDisponibleException;
import org.junit.jupiter.api.Test;

class BuscadorExternoTest {

    private static ExternoProperties propiedades(String llave, String contacto) {
        return new ExternoProperties(
                new ExternoProperties.Usda("http://localhost:1", llave, 300, 100, "Foundation,SR Legacy", 20),
                new ExternoProperties.OpenFoodFacts("http://localhost:1", contacto, 300, 10));
    }

    @Test
    void sinLlaveNiContactoLasFuentesDeberianQuedarNoConfiguradasSinRomperElArranque() {
        ExternoProperties sinConfigurar = propiedades("", "");
        BuscadorExterno buscador =
                new BuscadorExterno(List.of(new UsdaFdcAdaptador(sinConfigurar), new OpenFoodFactsAdaptador(sinConfigurar)));

        assertThatThrownBy(() -> buscador.fuenteConfigurada(FuenteAlimento.USDA_FDC))
                .isInstanceOf(ServicioExternoNoDisponibleException.class)
                .hasMessageContaining("no está configurada");
        assertThatThrownBy(() -> buscador.fuenteConfigurada(FuenteAlimento.OPEN_FOOD_FACTS))
                .isInstanceOf(ServicioExternoNoDisponibleException.class);
    }

    @Test
    void conLlaveYContactoLasFuentesDeberianEstarDisponibles() {
        ExternoProperties configuradas = propiedades("llave", "contacto@nutrisaas.mx");
        BuscadorExterno buscador =
                new BuscadorExterno(List.of(new UsdaFdcAdaptador(configuradas), new OpenFoodFactsAdaptador(configuradas)));

        assertThat(buscador.fuenteConfigurada(FuenteAlimento.USDA_FDC).atribucion()).contains("USDA");
        assertThat(buscador.fuenteConfigurada(FuenteAlimento.OPEN_FOOD_FACTS).atribucion()).contains("ODbL");
    }
}
