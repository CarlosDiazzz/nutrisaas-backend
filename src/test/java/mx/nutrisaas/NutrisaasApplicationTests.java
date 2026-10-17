package mx.nutrisaas;

import mx.nutrisaas.support.PruebaDeIntegracion;
import org.junit.jupiter.api.Test;

@PruebaDeIntegracion
class NutrisaasApplicationTests {

    @Test
    void deberiaArrancarElContextoDeSpring() {
        // Si el contexto no arranca (incluida la validación de las entidades contra el esquema), falla antes de llegar aquí.
    }
}
