package mx.nutrisaas.consultorio.domain;

/** Estado operativo de un consultorio. Un consultorio suspendido no se borra: solo pierde el acceso de su personal. */
public enum EstadoConsultorio {
    ACTIVO,
    SUSPENDIDO
}
