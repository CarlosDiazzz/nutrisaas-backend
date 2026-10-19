package mx.nutrisaas.invitaciones.dto;

/** Estado de la cuenta móvil de un paciente. Se calcula; no se guarda. */
public enum EstadoCuentaMovil {
    SIN_CUENTA,
    PENDIENTE,
    VENCIDA,
    ACTIVA
}
