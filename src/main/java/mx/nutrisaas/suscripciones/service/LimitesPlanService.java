package mx.nutrisaas.suscripciones.service;

import java.util.function.LongSupplier;

/** Límites del plan del consultorio. */
public interface LimitesPlanService {

    /**
     * Verifica que el consultorio pueda tener un paciente activo más. Bloquea al consultorio
     * ({@code SELECT … FOR UPDATE}) hasta que termine la transacción del llamador y recién entonces cuenta, así
     * dos altas simultáneas no se pasan del límite.
     *
     * @param pacientesActivos cuenta los pacientes activos; se invoca con el consultorio ya bloqueado
     * @throws mx.nutrisaas.suscripciones.domain.LimitePacientesException si ya se llegó al máximo
     */
    void verificarAltaDePaciente(Long consultorioId, LongSupplier pacientesActivos);
}
