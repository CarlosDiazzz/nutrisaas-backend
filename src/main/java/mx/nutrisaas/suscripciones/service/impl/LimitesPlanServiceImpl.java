package mx.nutrisaas.suscripciones.service.impl;

import java.util.function.LongSupplier;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.suscripciones.domain.EstadoSuscripcion;
import mx.nutrisaas.suscripciones.domain.LimitePacientesException;
import mx.nutrisaas.suscripciones.service.LimitesPlanService;
import mx.nutrisaas.suscripciones.service.SituacionSuscripcionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LimitesPlanServiceImpl implements LimitesPlanService {

    private final ConsultorioService consultorios;
    private final SituacionSuscripcionService situaciones;

    public LimitesPlanServiceImpl(ConsultorioService consultorios, SituacionSuscripcionService situaciones) {
        this.consultorios = consultorios;
        this.situaciones = situaciones;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void verificarAltaDePaciente(Long consultorioId, LongSupplier pacientesActivos) {
        consultorios.bloquear(consultorioId);
        EstadoSuscripcion estado = situaciones.obtener(consultorioId);
        Integer maximo = estado.maxPacientes();
        if (maximo != null && pacientesActivos.getAsLong() >= maximo) {
            throw new LimitePacientesException(maximo, estado.planNombre());
        }
    }
}
