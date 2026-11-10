package mx.nutrisaas.support;

import mx.nutrisaas.support.ClienteApi.Sesion;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Arma los consultorios de la tabla de valores de prueba del Sprint 4: registra el consultorio por la API (con su
 * nutriólogo y su prueba de 30 días) y reemplaza sus periodos y su estado por los del escenario.
 */
public class EscenarioSuscripcion {

    /** Un periodo de la tabla: {@code [inicio, fin)}, con fechas «MM-dd» de 2026. */
    public record Periodo(String plan, String inicio, String fin, boolean esPrueba) {}

    public static Periodo pagado(String plan, String inicio, String fin) {
        return new Periodo(plan, "2026-" + inicio, "2026-" + fin, false);
    }

    public static Periodo prueba(String inicio, String fin) {
        return new Periodo("Profesional", "2026-" + inicio, "2026-" + fin, true);
    }

    private final ClienteApi api;
    private final JdbcTemplate jdbc;

    public EscenarioSuscripcion(ClienteApi api, JdbcTemplate jdbc) {
        this.api = api;
        this.jdbc = jdbc;
    }

    /** Registra el consultorio y deja exactamente los periodos indicados (con su precio de catálogo, o 0 en la prueba). */
    public Sesion consultorio(String nombre, Periodo... periodos) throws Exception {
        Sesion sesion = api.registrar(nombre);
        reemplazarPeriodos(sesion.consultorioId(), periodos);
        return sesion;
    }

    public void reemplazarPeriodos(Long consultorioId, Periodo... periodos) {
        jdbc.update("DELETE FROM pagos_suscripcion WHERE consultorio_id = ?", consultorioId);
        jdbc.update("DELETE FROM suscripciones WHERE consultorio_id = ?", consultorioId);
        for (Periodo periodo : periodos) {
            jdbc.update(
                    "INSERT INTO suscripciones (consultorio_id, plan_id, es_prueba, precio_mensual, fecha_inicio, fecha_fin) "
                            + "SELECT ?, id, ?, CASE WHEN ? THEN 0 ELSE precio_mensual END, ?::date, ?::date "
                            + "FROM planes_suscripcion WHERE nombre = ?",
                    consultorioId, periodo.esPrueba(), periodo.esPrueba(), periodo.inicio(), periodo.fin(), periodo.plan());
        }
    }

    public void cambiarEstado(Long consultorioId, String estado) {
        jdbc.update("UPDATE consultorios SET estado = ? WHERE id = ?", estado, consultorioId);
    }

    /** Agrega {@code cantidad} pacientes activos de relleno (sin expediente: solo cuentan para el límite del plan). */
    public void agregarPacientesActivos(Long consultorioId, int cantidad) {
        jdbc.update(
                "INSERT INTO pacientes (consultorio_id, nombre, primer_apellido, fecha_nacimiento, sexo) "
                        + "SELECT ?, 'Relleno ' || g, 'Prueba', DATE '1990-01-01', 'F' FROM generate_series(1, ?) g",
                consultorioId, cantidad);
    }
}
