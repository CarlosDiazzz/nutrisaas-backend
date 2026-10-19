package mx.nutrisaas.support;

import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

/** Apunta las fuentes externas al servidor simulado, con llave y contacto ficticios. */
public class ExternoSimuladoInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    @Override
    public void initialize(ConfigurableApplicationContext contexto) {
        String url = ServidorExternoSimulado.url();
        TestPropertyValues.of(
                        "nutrisaas.externo.usda.url=" + url + "/fdc/v1",
                        "nutrisaas.externo.usda.api-key=llave-de-prueba",
                        "nutrisaas.externo.usda.tiempo-maximo-ms=800",
                        "nutrisaas.externo.open-food-facts.url=" + url,
                        "nutrisaas.externo.open-food-facts.contacto=pruebas@nutrisaas.mx",
                        "nutrisaas.externo.open-food-facts.tiempo-maximo-ms=800",
                        "nutrisaas.push.url=" + url + "/push/send",
                        "nutrisaas.push.tiempo-maximo-ms=800")
                .applyTo(contexto);
    }
}
