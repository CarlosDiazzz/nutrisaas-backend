package mx.nutrisaas.calculos.service;

import mx.nutrisaas.calculos.dto.RequerimientoRequest;
import mx.nutrisaas.calculos.dto.RequerimientoResponse;

/** Calcula el requerimiento energético y de macronutrientes de un paciente. No guarda nada. */
public interface CalculoRequerimientoService {

    /**
     * @throws mx.nutrisaas.shared.exception.RecursoNoEncontradoException si el paciente o la consulta no son del consultorio
     * @throws mx.nutrisaas.shared.exception.ReglaDeNegocioException si el paciente no tiene mediciones
     * @throws mx.nutrisaas.calculos.dominio.CalculoInvalidoException si los datos violan las reglas del cálculo (400)
     */
    RequerimientoResponse calcular(RequerimientoRequest solicitud);
}
