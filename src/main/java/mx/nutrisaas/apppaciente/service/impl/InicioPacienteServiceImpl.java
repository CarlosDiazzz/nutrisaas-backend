package mx.nutrisaas.apppaciente.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import mx.nutrisaas.agenda.domain.Cita;
import mx.nutrisaas.agenda.service.AgendaService;
import mx.nutrisaas.apppaciente.dto.InicioPacienteResponse;
import mx.nutrisaas.apppaciente.dto.InicioPacienteResponse.MenuDeHoy;
import mx.nutrisaas.apppaciente.dto.InicioPacienteResponse.ProximaCita;
import mx.nutrisaas.apppaciente.dto.InicioPacienteResponse.TiempoDeHoy;
import mx.nutrisaas.apppaciente.dto.InicioPacienteResponse.UltimoPeso;
import mx.nutrisaas.apppaciente.service.InicioPacienteService;
import mx.nutrisaas.catalogo.dto.TiempoComidaResponse;
import mx.nutrisaas.catalogo.service.CatalogoService;
import mx.nutrisaas.consultorio.domain.Consultorio;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.nutriologo.service.NutriologoService;
import mx.nutrisaas.notificaciones.service.NotificacionService;
import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.paciente.service.CuentaPacienteService;
import mx.nutrisaas.planes.domain.PlanAlimentacion;
import mx.nutrisaas.planes.dto.DistribucionResponse;
import mx.nutrisaas.planes.dto.MenuResponse;
import mx.nutrisaas.planes.service.MenuService;
import mx.nutrisaas.planes.service.PlanService;
import mx.nutrisaas.progreso.service.ProgresoPacienteService;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InicioPacienteServiceImpl implements InicioPacienteService {

    private static final String SEPARADOR_DE_ALIMENTOS = ", ";
    private static final String ULTIMO_SEPARADOR = " y ";

    private final CuentaPacienteService cuentas;
    private final ConsultorioService consultorios;
    private final NutriologoService nutriologos;
    private final AgendaService agenda;
    private final PlanService planes;
    private final MenuService menus;
    private final CatalogoService catalogo;
    private final ProgresoPacienteService progreso;
    private final NotificacionService notificaciones;
    private final Clock reloj;

    public InicioPacienteServiceImpl(
            CuentaPacienteService cuentas,
            ConsultorioService consultorios,
            NutriologoService nutriologos,
            AgendaService agenda,
            PlanService planes,
            MenuService menus,
            CatalogoService catalogo,
            ProgresoPacienteService progreso,
            NotificacionService notificaciones,
            Clock reloj) {
        this.cuentas = cuentas;
        this.consultorios = consultorios;
        this.nutriologos = nutriologos;
        this.agenda = agenda;
        this.planes = planes;
        this.menus = menus;
        this.catalogo = catalogo;
        this.progreso = progreso;
        this.notificaciones = notificaciones;
        this.reloj = reloj;
    }

    @Override
    @Transactional(readOnly = true)
    public InicioPacienteResponse obtenerInicio() {
        Paciente paciente = cuentas.obtenerActivo(TenantContext.consultorioIdActual(), TenantContext.pacienteIdActual());
        Consultorio consultorio = consultorios.obtener(paciente.getConsultorioId());
        ZoneId zona = ZoneId.of(consultorio.getZonaHoraria());
        // "Hoy" es el día en la zona del consultorio, no el del teléfono ni el del servidor.
        LocalDate hoy = LocalDate.now(reloj.withZone(zona));
        return new InicioPacienteResponse(
                paciente.getNombre(),
                hoy,
                consultorio.getZonaHoraria(),
                proximaCita(paciente, consultorio),
                menuDeHoy(paciente, hoy),
                ultimoPeso(paciente, zona),
                notificaciones.contarSinLeer(TenantContext.usuarioIdActual()));
    }

    private ProximaCita proximaCita(Paciente paciente, Consultorio consultorio) {
        return agenda.proximaDelPaciente(paciente.getConsultorioId(), paciente.getId(), reloj.instant())
                .map(cita -> new ProximaCita(
                        cita.getInicio(), cita.getFin(), nombreDelNutriologo(cita), consultorio.getNombre()))
                .orElse(null);
    }

    private String nombreDelNutriologo(Cita cita) {
        return nutriologos.obtenerPorUsuarioId(cita.getNutriologoId()).nombreCompleto();
    }

    private MenuDeHoy menuDeHoy(Paciente paciente, LocalDate hoy) {
        PlanAlimentacion plan = planes.vigenteDelPaciente(paciente.getConsultorioId(), paciente.getId(), hoy).orElse(null);
        if (plan == null) {
            return null;
        }
        int dia = hoy.getDayOfWeek().getValue();
        Map<String, BigDecimal> kcalPorTiempo = planes.obtenerDistribucion(plan.getId()).energiaPorTiempo().stream()
                .collect(Collectors.toMap(DistribucionResponse.EnergiaPorTiempo::tiempoComida, DistribucionResponse.EnergiaPorTiempo::kcal));
        Map<String, String> nombresDeTiempo = catalogo.listarTiemposComida().stream()
                .collect(Collectors.toMap(TiempoComidaResponse::codigo, TiempoComidaResponse::nombre));
        List<TiempoDeHoy> tiempos = menus.obtener(plan.getId()).tiempos().stream()
                .filter(tiempo -> tiempo.diaSemana() == dia && !tiempo.alimentos().isEmpty())
                .map(tiempo -> new TiempoDeHoy(
                        tiempo.tiempoComida(),
                        nombresDeTiempo.get(tiempo.tiempoComida()),
                        unirNombres(tiempo.alimentos()),
                        kcalPorTiempo.getOrDefault(tiempo.tiempoComida(), BigDecimal.ZERO)))
                .toList();
        return new MenuDeHoy(plan.getNombre(), plan.getKcalObjetivo(), dia, tiempos);
    }

    private UltimoPeso ultimoPeso(Paciente paciente, ZoneId zona) {
        return progreso.ultimoPeso(paciente.getConsultorioId(), paciente.getId(), zona)
                .map(peso -> new UltimoPeso(peso.pesoKg(), peso.fecha(), peso.origen()))
                .orElse(null);
    }

    /** ["Huevo", "Tortilla", "Jitomate"] → "Huevo, Tortilla y Jitomate". */
    public static String unirNombres(List<MenuResponse.Alimento> alimentos) {
        List<String> nombres = alimentos.stream().map(MenuResponse.Alimento::nombre).toList();
        if (nombres.size() == 1) {
            return nombres.get(0);
        }
        String iniciales = String.join(SEPARADOR_DE_ALIMENTOS, nombres.subList(0, nombres.size() - 1));
        return iniciales + ULTIMO_SEPARADOR + nombres.get(nombres.size() - 1);
    }
}
