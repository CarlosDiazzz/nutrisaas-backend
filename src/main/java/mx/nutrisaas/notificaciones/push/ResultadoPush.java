package mx.nutrisaas.notificaciones.push;

/** Lo que pasó con el push de un dispositivo. */
public record ResultadoPush(String token, Estado estado, String detalle) {

    public enum Estado {
        /** Expo lo aceptó (no garantiza que el teléfono lo reciba). */
        ACEPTADO,
        /** El token ya no existe: hay que borrar el dispositivo. */
        DISPOSITIVO_NO_REGISTRADO,
        /** Falló por otra razón; la notificación sigue en la bandeja. */
        ERROR
    }
}
