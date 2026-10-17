package mx.nutrisaas.catalogo.service;

import mx.nutrisaas.catalogo.dto.AlimentoRequest;
import mx.nutrisaas.catalogo.dto.AlimentoResponse;

/** Alimentos que el consultorio importa de bases abiertas o captura a mano. Los del SMAE no se tocan. */
public interface AlimentoConsultorioService {

    /**
     * Importa (USDA, Open Food Facts) o crea (PROPIO) un alimento del consultorio del usuario.
     *
     * @throws mx.nutrisaas.shared.exception.ConflictoException si ya importó ese alimento externo
     */
    AlimentoResponse crear(AlimentoRequest solicitud);

    /** Edita un alimento del consultorio; uno de otro consultorio responde 404 y uno del SMAE, 422. */
    AlimentoResponse actualizar(Long id, AlimentoRequest solicitud);

    /** Borra el alimento; si algún menú ya lo usa solo lo desactiva para no romper el menú. */
    void eliminar(Long id);
}
