package mx.nutrisaas.planes.service.impl;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import mx.nutrisaas.catalogo.dto.GrupoResponse;
import mx.nutrisaas.catalogo.dto.SubgrupoResponse;
import mx.nutrisaas.catalogo.dto.TiempoComidaResponse;
import mx.nutrisaas.catalogo.service.CatalogoService;
import mx.nutrisaas.consultorio.service.ConsultorioService;
import mx.nutrisaas.nutriologo.domain.Nutriologo;
import mx.nutrisaas.nutriologo.service.NutriologoService;
import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.paciente.service.PacienteService;
import mx.nutrisaas.planes.dto.DistribucionResponse;
import mx.nutrisaas.planes.dto.MenuResponse;
import mx.nutrisaas.planes.dto.PlanResponse;
import mx.nutrisaas.planes.pdf.GeneradorPdfPlan;
import mx.nutrisaas.planes.pdf.PlanPdfModelo;
import mx.nutrisaas.planes.pdf.PlanPdfModelo.DiaMenu;
import mx.nutrisaas.planes.pdf.PlanPdfModelo.FilaEquivalentes;
import mx.nutrisaas.planes.pdf.PlanPdfModelo.TiempoMenu;
import mx.nutrisaas.planes.service.MenuService;
import mx.nutrisaas.planes.service.PlanPdfService;
import mx.nutrisaas.planes.service.PlanService;
import mx.nutrisaas.shared.bitacora.AccionBitacora;
import mx.nutrisaas.shared.bitacora.BitacoraService;
import mx.nutrisaas.shared.bitacora.ResultadoBitacora;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlanPdfServiceImpl implements PlanPdfService {

    private static final String RECURSO = "PLAN";
    private static final String CELDA_VACIA = "–";
    private static final String NOTA_INTERCAMBIO =
            "Los alimentos de un mismo grupo pueden intercambiarse respetando el número de equivalentes.";
    private static final Locale ESPANOL = Locale.forLanguageTag("es-MX");
    private static final DateTimeFormatter FECHA_LARGA = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", ESPANOL);
    private static final DateTimeFormatter FECHA_ISO = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final String[] DIAS = {"lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"};
    private static final Map<String, String> TIEMPOS_CORTOS = Map.of(
            "DESAYUNO", "Desayuno",
            "COLACION_MATUTINA", "Col. mat.",
            "COMIDA", "Comida",
            "COLACION_VESPERTINA", "Col. vesp.",
            "CENA", "Cena");
    private static final String GRUPO_ORIGEN_ANIMAL = "Alimentos de origen animal";

    private final PlanService planes;
    private final MenuService menus;
    private final CatalogoService catalogo;
    private final PacienteService pacientes;
    private final NutriologoService nutriologos;
    private final ConsultorioService consultorio;
    private final GeneradorPdfPlan generador;
    private final BitacoraService bitacora;

    public PlanPdfServiceImpl(
            PlanService planes,
            MenuService menus,
            CatalogoService catalogo,
            PacienteService pacientes,
            NutriologoService nutriologos,
            ConsultorioService consultorio,
            GeneradorPdfPlan generador,
            BitacoraService bitacora) {
        this.planes = planes;
        this.menus = menus;
        this.catalogo = catalogo;
        this.pacientes = pacientes;
        this.nutriologos = nutriologos;
        this.consultorio = consultorio;
        this.generador = generador;
        this.bitacora = bitacora;
    }

    @Override
    @Transactional(readOnly = true)
    public Descarga generar(Long planId) {
        PlanResponse plan = planes.obtener(planId);
        Paciente paciente = plan.pacienteId() == null ? null : pacientes.obtenerDelConsultorio(plan.pacienteId());
        Nutriologo autor = nutriologos.obtenerDelConsultorio(plan.nutriologoId());
        LocalDate hoy = consultorio.hoy();
        List<TiempoComidaResponse> tiempos = catalogo.listarTiemposComida();

        PlanPdfModelo modelo = new PlanPdfModelo(
                consultorio.obtenerActual().nombre(),
                autor.nombreCompleto(),
                autor.getCedulaProfesional() == null || autor.getCedulaProfesional().isBlank() ? null : autor.getCedulaProfesional(),
                FECHA_LARGA.format(hoy),
                paciente == null ? null : paciente.nombreCompleto(),
                plan.nombre(),
                energia(plan),
                tiempos.stream().map(t -> TIEMPOS_CORTOS.getOrDefault(t.codigo(), t.nombre())).toList(),
                filas(planes.obtenerDistribucion(planId), tiempos),
                dias(menus.obtener(planId), tiempos),
                NOTA_INTERCAMBIO);
        byte[] pdf = generador.generar(modelo);

        bitacora.registrarAlConfirmar(
                AccionBitacora.DESCARGAR_PLAN_PDF,
                ResultadoBitacora.EXITO,
                TenantContext.usuarioIdActual(),
                TenantContext.consultorioIdActual(),
                RECURSO,
                planId);
        return new Descarga(pdf, nombreDeArchivo(paciente, plan, hoy));
    }

    private static String energia(PlanResponse plan) {
        return "%s kcal · P %s %% · L %s %% · HC %s %%"
                .formatted(miles(plan.kcalObjetivo()), numero(plan.proteinaPct()), numero(plan.lipidosPct()), numero(plan.hidratosPct()));
    }

    private List<FilaEquivalentes> filas(DistribucionResponse distribucion, List<TiempoComidaResponse> tiempos) {
        Map<Short, String> etiquetas = new LinkedHashMap<>();
        for (GrupoResponse grupo : catalogo.listarGrupos()) {
            for (SubgrupoResponse subgrupo : grupo.subgrupos()) {
                etiquetas.put(subgrupo.id(), etiquetaDeSubgrupo(subgrupo.nombre(), grupo.nombre()));
            }
        }
        Map<String, BigDecimal> celdas = distribucion.celdas().stream()
                .collect(Collectors.toMap(c -> c.tiempoComida() + "|" + c.subgrupoId(), DistribucionResponse.Celda::equivalentes));
        Map<Short, DistribucionResponse.Fila> usadas = distribucion.filas().stream()
                .collect(Collectors.toMap(DistribucionResponse.Fila::subgrupoId, f -> f));
        List<FilaEquivalentes> filas = new ArrayList<>();
        // En el orden del catálogo (el mismo de la cuadrícula del editor), no en el de los identificadores.
        for (Map.Entry<Short, String> subgrupo : etiquetas.entrySet()) {
            DistribucionResponse.Fila fila = usadas.get(subgrupo.getKey());
            if (fila == null) {
                continue;
            }
            List<String> porTiempo = tiempos.stream()
                    .map(t -> celdas.containsKey(t.codigo() + "|" + fila.subgrupoId())
                            ? numero(celdas.get(t.codigo() + "|" + fila.subgrupoId()))
                            : CELDA_VACIA)
                    .toList();
            filas.add(new FilaEquivalentes(subgrupo.getValue(), porTiempo, numero(fila.equivalentes())));
        }
        return filas;
    }

    /** Un día por cada día con alimentos; los vacíos se omiten. */
    private static List<DiaMenu> dias(MenuResponse menu, List<TiempoComidaResponse> tiempos) {
        Map<Integer, List<MenuResponse.Tiempo>> porDia = menu.tiempos().stream()
                .filter(t -> !t.alimentos().isEmpty())
                .collect(Collectors.groupingBy(MenuResponse.Tiempo::diaSemana));
        Map<String, Integer> orden = new LinkedHashMap<>();
        tiempos.forEach(t -> orden.put(t.codigo(), (int) t.orden()));
        List<DiaMenu> dias = new ArrayList<>();
        for (int dia = 1; dia <= DIAS.length; dia++) {
            List<MenuResponse.Tiempo> delDia = porDia.get(dia);
            if (delDia == null) {
                continue;
            }
            Map<String, String> nombres = tiempos.stream().collect(Collectors.toMap(TiempoComidaResponse::codigo, TiempoComidaResponse::nombre));
            List<TiempoMenu> lineas = delDia.stream()
                    .sorted(Comparator.comparing(t -> orden.getOrDefault(t.tiempoComida(), Integer.MAX_VALUE)))
                    .map(t -> new TiempoMenu(nombres.getOrDefault(t.tiempoComida(), t.tiempoComida()), alimentos(t) + "."))
                    .toList();
            dias.add(new DiaMenu(DIAS[dia - 1], lineas));
        }
        return dias;
    }

    private static String alimentos(MenuResponse.Tiempo tiempo) {
        return tiempo.alimentos().stream()
                .map(a -> minuscula(a.nombre()) + " (" + a.porcion() + ")")
                .collect(Collectors.joining(", "));
    }

    private static String etiquetaDeSubgrupo(String nombre, String grupo) {
        return GRUPO_ORIGEN_ANIMAL.equals(grupo) ? "AOA " + minuscula(nombre) : nombre;
    }

    private static String minuscula(String texto) {
        return texto.isEmpty() ? texto : Character.toLowerCase(texto.charAt(0)) + texto.substring(1);
    }

    /** 1600 → "1,600"; 20.0 → "20". */
    private static String miles(BigDecimal valor) {
        return new DecimalFormat("#,##0.#", DecimalFormatSymbols.getInstance(Locale.US)).format(valor);
    }

    private static String numero(BigDecimal valor) {
        return valor.stripTrailingZeros().toPlainString();
    }

    private static String nombreDeArchivo(Paciente paciente, PlanResponse plan, LocalDate hoy) {
        String base = paciente == null ? plan.nombre() : paciente.getPrimerApellido();
        String limpio = Normalizer.normalize(base, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
        return "plan-" + (limpio.isEmpty() ? "plan" : limpio) + "-" + FECHA_ISO.format(hoy) + ".pdf";
    }
}
