package mx.nutrisaas.admin.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import mx.nutrisaas.admin.dto.PlanAdminRequest;
import mx.nutrisaas.admin.dto.PlanAdminResponse;
import mx.nutrisaas.admin.service.PlanesAdminService;
import mx.nutrisaas.admin.service.SituacionesAdmin;
import mx.nutrisaas.admin.service.SituacionesAdmin.Fila;
import mx.nutrisaas.shared.bitacora.AccionBitacora;
import mx.nutrisaas.shared.bitacora.BitacoraService;
import mx.nutrisaas.shared.bitacora.ResultadoBitacora;
import mx.nutrisaas.shared.exception.RecursoNoEncontradoException;
import mx.nutrisaas.shared.tenant.TenantContext;
import mx.nutrisaas.suscripciones.domain.PlanSuscripcion;
import mx.nutrisaas.suscripciones.service.GestionSuscripcionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlanesAdminServiceImpl implements PlanesAdminService {

    private static final String RECURSO_PLAN = "PLAN_SUSCRIPCION";

    private final GestionSuscripcionService suscripciones;
    private final SituacionesAdmin situaciones;
    private final BitacoraService bitacora;

    public PlanesAdminServiceImpl(GestionSuscripcionService suscripciones, SituacionesAdmin situaciones, BitacoraService bitacora) {
        this.suscripciones = suscripciones;
        this.situaciones = situaciones;
        this.bitacora = bitacora;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanAdminResponse> listar() {
        Map<Short, Long> consultoriosPorPlan = situaciones.todos().stream()
                .filter(f -> f.estado().inicio() != null && f.estado().planId() != null)
                .collect(Collectors.groupingBy(f -> f.estado().planId(), Collectors.counting()));
        return suscripciones.listarPlanes().stream()
                .map(p -> aResponse(p, consultoriosPorPlan.getOrDefault(p.getId(), 0L)))
                .toList();
    }

    @Override
    public PlanAdminResponse crear(PlanAdminRequest solicitud) {
        PlanSuscripcion plan = suscripciones.crearPlan(
                solicitud.nombre(), solicitud.precioMensual(), solicitud.maxPacientes(), solicitud.maxNutriologos());
        bitacora.registrarConDetalle(
                AccionBitacora.ADMIN_EDITAR_PLAN,
                ResultadoBitacora.EXITO,
                TenantContext.usuarioIdActual(),
                null,
                RECURSO_PLAN,
                plan.getId().longValue(),
                "Creó el plan %s ($%s)".formatted(plan.getNombre(), plan.getPrecioMensual().toPlainString()));
        return aResponse(plan, 0);
    }

    @Override
    public PlanAdminResponse editar(Short id, PlanAdminRequest solicitud) {
        PlanSuscripcion antes = suscripciones.listarPlanes().stream()
                .filter(p -> p.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("Plan no encontrado."));
        // Se guarda lo que había antes de editar, para que la bitácora diga qué cambió.
        String cambios = describirCambios(antes, solicitud);
        boolean activo = solicitud.activo() == null ? antes.estaActivo() : solicitud.activo();
        PlanSuscripcion editado = suscripciones.editarPlan(
                id, solicitud.nombre(), solicitud.precioMensual(), solicitud.maxPacientes(), solicitud.maxNutriologos(), activo);
        bitacora.registrarConDetalle(
                AccionBitacora.ADMIN_EDITAR_PLAN,
                ResultadoBitacora.EXITO,
                TenantContext.usuarioIdActual(),
                null,
                RECURSO_PLAN,
                id.longValue(),
                cambios);
        long consultorios = situaciones.todos().stream()
                .filter(f -> f.estado().inicio() != null && id.equals(f.estado().planId()))
                .count();
        return aResponse(editado, consultorios);
    }

    private static String describirCambios(PlanSuscripcion antes, PlanAdminRequest nuevo) {
        List<String> cambios = new ArrayList<>();
        if (!antes.getNombre().equals(nuevo.nombre().trim())) {
            cambios.add("nombre %s → %s".formatted(antes.getNombre(), nuevo.nombre().trim()));
        }
        if (antes.getPrecioMensual().compareTo(nuevo.precioMensual()) != 0) {
            cambios.add("precio $%s → $%s".formatted(dinero(antes.getPrecioMensual()), dinero(nuevo.precioMensual())));
        }
        if (!Objects.equals(antes.getMaxPacientes(), nuevo.maxPacientes())) {
            cambios.add("máx. pacientes %s → %s".formatted(limite(antes.getMaxPacientes()), limite(nuevo.maxPacientes())));
        }
        if (!Objects.equals(antes.getMaxNutriologos(), nuevo.maxNutriologos())) {
            cambios.add("máx. nutriólogos %s → %s".formatted(limite(antes.getMaxNutriologos()), limite(nuevo.maxNutriologos())));
        }
        if (nuevo.activo() != null && nuevo.activo() != antes.estaActivo()) {
            cambios.add(nuevo.activo() ? "activado" : "desactivado");
        }
        return "Plan %s: %s".formatted(antes.getNombre(), cambios.isEmpty() ? "sin cambios" : String.join("; ", cambios));
    }

    private static String dinero(BigDecimal monto) {
        return monto.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    private static String limite(Integer maximo) {
        return maximo == null ? "ilimitado" : maximo.toString();
    }

    private static PlanAdminResponse aResponse(PlanSuscripcion plan, long consultorios) {
        return new PlanAdminResponse(
                plan.getId(),
                plan.getNombre(),
                plan.getPrecioMensual(),
                plan.getMaxPacientes(),
                plan.getMaxNutriologos(),
                plan.estaActivo(),
                consultorios);
    }
}
