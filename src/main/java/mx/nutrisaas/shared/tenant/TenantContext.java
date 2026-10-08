package mx.nutrisaas.shared.tenant;

import java.util.UUID;

/**
 * Identifica el consultorio (tenant) de la petición actual.
 *
 * <p>TODO (HU-06): el {@code consultorioId} se obtendrá del JWT ya validado
 * (claim de consultorio en el {@code SecurityContext}) y <b>nunca</b> del body,
 * de un {@code @PathVariable} ni de un {@code @RequestParam}. Toda consulta de
 * datos de un consultorio debe filtrar por este valor.
 */
public final class TenantContext {

    private TenantContext() {}

    public static UUID consultorioIdActual() {
        // TODO (HU-06): leer el claim del JWT desde el SecurityContext.
        throw new UnsupportedOperationException("Pendiente de implementar en HU-06");
    }
}
