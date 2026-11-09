package mx.nutrisaas.shared.bitacora;

import java.time.Instant;

/**
 * Registro de accesos (NOM-024 y LFPDPPP). Solo guarda identificadores,
 * nunca datos personales.
 */
public interface BitacoraService {

    /**
     * Inserta un registro en una transacción propia, de modo que se conserve
     * aunque la transacción de la operación original se revierta.
     *
     * @param usuarioId usuario que actúa (nulo si aún no se identificó)
     * @param consultorioId consultorio del usuario (nulo si no aplica)
     * @param recurso nombre del recurso afectado, por ejemplo {@code PACIENTE}
     * @param recursoId identificador del recurso afectado
     */
    void registrar(
            AccionBitacora accion,
            ResultadoBitacora resultado,
            Long usuarioId,
            Long consultorioId,
            String recurso,
            Long recursoId);

    /**
     * Igual que {@link #registrar}, pero espera a que la transacción en curso se confirme.
     * Así una operación que falla al guardar (por ejemplo, por una restricción) no queda
     * registrada como exitosa. Sin transacción activa registra de inmediato.
     */
    void registrarAlConfirmar(
            AccionBitacora accion,
            ResultadoBitacora resultado,
            Long usuarioId,
            Long consultorioId,
            String recurso,
            Long recursoId);

    /**
     * Registra solo si el usuario no tiene ya esa acción desde {@code desde} (por ejemplo, el inicio del día en la
     * zona del consultorio): para consultas frecuentes que no deben llenar la bitácora. La verificación y el
     * INSERT son una sola sentencia; dos peticiones simultáneas podrían duplicar el registro, lo cual es tolerable.
     */
    void registrarUnaVezDesde(
            AccionBitacora accion,
            Long usuarioId,
            Long consultorioId,
            String recurso,
            Long recursoId,
            Instant desde);

    /**
     * Igual que {@link #registrar}, con una descripción corta de la operación ({@code detalle}, hasta 255 caracteres):
     * la bitácora de administración muestra, por ejemplo, el motivo de una suspensión. Nunca datos de pacientes.
     */
    void registrarConDetalle(
            AccionBitacora accion,
            ResultadoBitacora resultado,
            Long usuarioId,
            Long consultorioId,
            String recurso,
            Long recursoId,
            String detalle);

    /**
     * Si el usuario ya tiene un registro exitoso de esa acción sobre ese recurso. Sirve para que una tarea
     * programada no repita un envío (el recurso lleva la fecha, por ejemplo {@code AVISO_2026-11-07}).
     */
    boolean existe(AccionBitacora accion, Long usuarioId, String recurso);
}
