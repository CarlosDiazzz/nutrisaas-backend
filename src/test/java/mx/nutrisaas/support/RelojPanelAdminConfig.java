package mx.nutrisaas.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Lo mismo que {@link RelojAjustableConfig}, pero como clase distinta: las pruebas del panel del administrador suman
 * <b>todos</b> los consultorios de la base, así que necesitan un contexto (y, con él, un PostgreSQL) para ellas solas.
 */
@TestConfiguration(proxyBeanMethods = false)
public class RelojPanelAdminConfig {

    @Bean
    @Primary
    RelojAjustable relojAjustable() {
        return new RelojAjustable(RelojAjustableConfig.HOY_A_LAS_DIEZ);
    }
}
