package mx.nutrisaas.support;

import static mx.nutrisaas.support.EscenarioSuscripcion.pagado;
import static mx.nutrisaas.support.EscenarioSuscripcion.prueba;

import java.util.ArrayList;
import java.util.List;
import mx.nutrisaas.support.ClienteApi.Sesion;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Los seis consultorios de la tabla de valores de prueba del Sprint 4 (hoy = 08/11/2026), con sus periodos, su estado y
 * sus pacientes activos. Cada uno se registra por la API (con su responsable y su prueba) y se ajusta por SQL.
 */
public class EscenarioAdmin {

    /** Las sesiones de los nutriólogos responsables de cada consultorio. */
    public record Consultorios(Sesion nutriSalud, Sesion mitla, Sesion vidaSana, Sesion alimenta, Sesion nutriFit, Sesion etla) {}

    private final ClienteApi api;
    private final JdbcTemplate jdbc;
    private final EscenarioSuscripcion escenario;
    private final List<Plantilla> plantillas = new ArrayList<>();

    /** Cómo debe quedar cada consultorio después de cada prueba. */
    private record Plantilla(Sesion sesion, String estado, EscenarioSuscripcion.Periodo[] periodos, List<Long> personal) {}

    public EscenarioAdmin(ClienteApi api, JdbcTemplate jdbc) {
        this.api = api;
        this.jdbc = jdbc;
        this.escenario = new EscenarioSuscripcion(api, jdbc);
    }

    public Consultorios crear() throws Exception {
        Sesion nutriSalud = registrar("NutriSalud", "Laura", "Méndez", 3, 142,
                prueba("09-01", "10-01"), pagado("Profesional", "10-01", "11-01"), pagado("Profesional", "11-01", "12-01"));
        Sesion mitla = registrar("Nutrición Integral Mitla", "Carmen", "Ruiz", 1, 18, prueba("10-13", "11-13"));
        Sesion vidaSana = registrar("Consultorio Vida Sana", "Pedro", "Gómez", 1, 30, pagado("Básico", "10-15", "11-15"));
        Sesion alimenta = registrar("Clínica Alimenta", "Rocío", "Velasco", 5, 388, pagado("Clínica", "11-06", "12-06"));
        Sesion nutriFit = registrar("NutriFit Huatulco", "Iván", "Morales", 2, 96, pagado("Profesional", "10-01", "11-01"));
        Sesion etla = registrar("Bienestar Etla", "Sara", "Jiménez", 1, 12, pagado("Básico", "11-01", "12-01"));
        escenario.cambiarEstado(etla.consultorioId(), "SUSPENDIDO");
        plantillas.set(plantillas.size() - 1, new Plantilla(etla, "SUSPENDIDO", plantillas.get(plantillas.size() - 1).periodos(), plantillas.get(plantillas.size() - 1).personal()));
        return new Consultorios(nutriSalud, mitla, vidaSana, alimenta, nutriFit, etla);
    }

    private Sesion registrar(
            String nombre, String responsable, String apellido, int nutriologos, int pacientes, EscenarioSuscripcion.Periodo... periodos)
            throws Exception {
        Sesion sesion = api.registrar(nombre, responsable, apellido);
        List<Long> personal = new ArrayList<>(List.of(sesion.usuarioId()));
        for (int i = 1; i < nutriologos; i++) {
            personal.add(api.agregarNutriologo(jdbc, sesion, "Colega " + i));
        }
        escenario.reemplazarPeriodos(sesion.consultorioId(), periodos);
        escenario.agregarPacientesActivos(sesion.consultorioId(), pacientes);
        plantillas.add(new Plantilla(sesion, "ACTIVO", periodos, personal));
        return sesion;
    }

    /**
     * Deja todo como lo creó {@link #crear()}: periodos y pagos, estado, pacientes (los que creó una prueba se dan de baja,
     * así no cuentan) y el catálogo de planes (precios, estado y planes nuevos). Las pruebas del panel lo llaman al terminar.
     */
    public void restablecer() {
        jdbc.update("DELETE FROM planes_suscripcion WHERE nombre NOT IN ('Básico', 'Profesional', 'Clínica')");
        jdbc.update("UPDATE planes_suscripcion SET activo = true");
        jdbc.update("UPDATE planes_suscripcion SET precio_mensual = 299 WHERE nombre = 'Básico'");
        jdbc.update("UPDATE planes_suscripcion SET precio_mensual = 499 WHERE nombre = 'Profesional'");
        jdbc.update("UPDATE planes_suscripcion SET precio_mensual = 899 WHERE nombre = 'Clínica'");
        for (Plantilla plantilla : plantillas) {
            Long id = plantilla.sesion().consultorioId();
            jdbc.update(
                    "UPDATE pacientes SET fecha_baja = now() WHERE consultorio_id = ? AND nombre NOT LIKE 'Relleno %' AND fecha_baja IS NULL", id);
            quitarPersonalDeMas(id, plantilla.personal());
            escenario.reemplazarPeriodos(id, plantilla.periodos());
            escenario.cambiarEstado(id, plantilla.estado());
        }
    }

    /** Borra los nutriólogos que una prueba agregó (con sus sesiones y su cuenta), para que los conteos vuelvan a ser los del escenario. */
    private void quitarPersonalDeMas(Long consultorioId, List<Long> personal) {
        for (Long usuarioId : jdbc.queryForList("SELECT usuario_id FROM nutriologos WHERE consultorio_id = ?", Long.class, consultorioId)) {
            if (!personal.contains(usuarioId)) {
                jdbc.update("DELETE FROM refresh_tokens WHERE usuario_id = ?", usuarioId);
                jdbc.update("DELETE FROM nutriologos WHERE usuario_id = ?", usuarioId);
                jdbc.update("DELETE FROM usuarios WHERE id = ?", usuarioId);
            }
        }
    }
}
