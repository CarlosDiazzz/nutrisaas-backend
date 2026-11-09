package mx.nutrisaas.apppaciente.service.impl;

import mx.nutrisaas.agenda.domain.Cita;
import mx.nutrisaas.agenda.service.AgendaService;
import mx.nutrisaas.apppaciente.dto.YoResponse;
import mx.nutrisaas.apppaciente.service.PerfilPacienteService;
import mx.nutrisaas.consultorio.domain.Consultorio;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.nutriologo.domain.Nutriologo;
import mx.nutrisaas.nutriologo.service.NutriologoService;
import mx.nutrisaas.paciente.domain.ConsentimientoPrivacidad;
import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.paciente.repository.ConsentimientoPrivacidadRepository;
import mx.nutrisaas.paciente.service.CuentaPacienteService;
import mx.nutrisaas.shared.tenant.TenantContext;
import mx.nutrisaas.usuario.service.UsuarioService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PerfilPacienteServiceImpl implements PerfilPacienteService {

    private final CuentaPacienteService cuentas;
    private final UsuarioService usuarios;
    private final NutriologoService nutriologos;
    private final ConsultorioService consultorios;
    private final AgendaService agenda;
    private final ConsentimientoPrivacidadRepository consentimientos;

    public PerfilPacienteServiceImpl(
            CuentaPacienteService cuentas,
            UsuarioService usuarios,
            NutriologoService nutriologos,
            ConsultorioService consultorios,
            AgendaService agenda,
            ConsentimientoPrivacidadRepository consentimientos) {
        this.cuentas = cuentas;
        this.usuarios = usuarios;
        this.nutriologos = nutriologos;
        this.consultorios = consultorios;
        this.agenda = agenda;
        this.consentimientos = consentimientos;
    }

    @Override
    @Transactional(readOnly = true)
    public YoResponse obtenerYo() {
        Long consultorioId = TenantContext.consultorioIdActual();
        Paciente paciente = cuentas.obtenerActivo(TenantContext.consultorioIdActual(), TenantContext.pacienteIdActual());
        Consultorio consultorio = consultorios.obtener(consultorioId);
        return new YoResponse(
                new YoResponse.Paciente(
                        paciente.getId(),
                        paciente.getNombre(),
                        paciente.nombreCompleto(),
                        usuarios.obtener(TenantContext.usuarioIdActual()).getEmail()),
                new YoResponse.Nutriologo(nutriologoDe(paciente).nombreCompleto()),
                new YoResponse.Consultorio(
                        consultorio.getNombre(), consultorio.getTelefono(), consultorio.getDireccion(), consultorio.getZonaHoraria()),
                consentimientos.vigentesDelPaciente(paciente.getId(), consultorioId).stream()
                        .findFirst()
                        .map(PerfilPacienteServiceImpl::aConsentimiento)
                        .orElse(null));
    }

    /** Quien lo atendió en su cita más reciente; sin citas, el responsable del consultorio. */
    private Nutriologo nutriologoDe(Paciente paciente) {
        return agenda.ultimaDelPaciente(paciente.getConsultorioId(), paciente.getId())
                .map(Cita::getNutriologoId)
                .map(nutriologos::obtenerPorUsuarioId)
                .orElseGet(() -> nutriologos.obtenerResponsable(paciente.getConsultorioId()));
    }

    private static YoResponse.Consentimiento aConsentimiento(ConsentimientoPrivacidad consentimiento) {
        return new YoResponse.Consentimiento(consentimiento.getVersionAviso(), consentimiento.getOtorgadoEn());
    }
}
