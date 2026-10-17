package mx.nutrisaas.planes.service;

import mx.nutrisaas.planes.dto.CopiarDiaRequest;
import mx.nutrisaas.planes.dto.MenuRequest;
import mx.nutrisaas.planes.dto.MenuResponse;

/** Menú semanal de un plan. Todo plan de otro consultorio responde 404; uno activo no se edita (409). */
public interface MenuService {

    MenuResponse obtener(Long planId);

    /**
     * Reemplaza el menú completo en una transacción. Suma los alimentos repetidos del mismo día y tiempo. Responde
     * 400 si el día, el tiempo, los equivalentes (múltiplos de 0.5) o el alimento (inexistente, ajeno o desactivado)
     * no son válidos.
     */
    MenuResponse reemplazar(Long planId, MenuRequest solicitud);

    /** Copia los alimentos de un día a otros, reemplazando lo que éstos tuvieran. */
    MenuResponse copiarDia(Long planId, CopiarDiaRequest solicitud);
}
