package mx.nutrisaas.progreso.service.impl;

import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.paciente.service.CuentaPacienteService;
import mx.nutrisaas.paciente.service.PacienteService;
import mx.nutrisaas.progreso.dto.ProgresoResponse;
import mx.nutrisaas.progreso.dto.RangoProgreso;
import mx.nutrisaas.progreso.service.ProgresoPacienteService;
import mx.nutrisaas.progreso.service.ProgresoService;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProgresoServiceImpl implements ProgresoService {

    private final ProgresoPacienteService progreso;
    private final CuentaPacienteService cuentas;
    private final PacienteService pacientes;
    private final ConsultorioService consultorios;

    public ProgresoServiceImpl(
            ProgresoPacienteService progreso,
            CuentaPacienteService cuentas,
            PacienteService pacientes,
            ConsultorioService consultorios) {
        this.progreso = progreso;
        this.cuentas = cuentas;
        this.pacientes = pacientes;
        this.consultorios = consultorios;
    }

    @Override
    @Transactional(readOnly = true)
    public ProgresoResponse delPacienteAutenticado(RangoProgreso rango) {
        return armar(cuentas.obtenerActivo(TenantContext.consultorioIdActual(), TenantContext.pacienteIdActual()), rango);
    }

    @Override
    @Transactional(readOnly = true)
    public ProgresoResponse deUnPaciente(Long pacienteId, RangoProgreso rango) {
        return armar(pacientes.obtenerDelConsultorio(pacienteId), rango);
    }

    private ProgresoResponse armar(Paciente paciente, RangoProgreso rango) {
        return progreso.obtener(
                paciente.getConsultorioId(), paciente.getId(), consultorios.zonaHorariaActual(), consultorios.hoy(), rango);
    }
}
