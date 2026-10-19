package mx.nutrisaas.planes.service;

import java.time.format.DateTimeFormatter;
import mx.nutrisaas.nutriologo.domain.Nutriologo;
import mx.nutrisaas.nutriologo.service.NutriologoService;
import mx.nutrisaas.notificaciones.domain.TipoNotificacion;
import mx.nutrisaas.notificaciones.service.NotificacionService;
import mx.nutrisaas.paciente.domain.Paciente;
import mx.nutrisaas.planes.domain.PlanAlimentacion;
import mx.nutrisaas.shared.tenant.TenantContext;
import org.springframework.stereotype.Component;

/** Avisa al paciente con cuenta móvil que su plan se activó: «Tienes un plan nuevo». */
@Component
public class AvisoPlanActivado {

    private static final String TITULO = "Tienes un plan nuevo";
    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final NotificacionService notificaciones;
    private final NutriologoService nutriologos;

    public AvisoPlanActivado(NotificacionService notificaciones, NutriologoService nutriologos) {
        this.notificaciones = notificaciones;
        this.nutriologos = nutriologos;
    }

    /** Sin cuenta móvil no hace nada. Se llama dentro de la transacción de la activación. */
    public void avisar(PlanAlimentacion plan, Paciente paciente) {
        if (paciente.getUsuarioId() == null) {
            return;
        }
        Nutriologo quienActiva = nutriologos.obtenerPorUsuarioId(TenantContext.usuarioIdActual());
        String mensaje = "%s %s activó tu plan «%s» desde el %s."
                .formatted(quienActiva.getNombre(), quienActiva.getPrimerApellido(), plan.getNombre(), FORMATO_FECHA.format(plan.getVigenteDesde()));
        notificaciones.notificar(paciente.getUsuarioId(), TipoNotificacion.PLAN, TITULO, mensaje, plan.getId());
    }
}
