package mx.nutrisaas.planes;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import mx.nutrisaas.paciente.domain.TipoAlergia;
import mx.nutrisaas.planes.service.AlergenosProperties;
import mx.nutrisaas.planes.service.ReglasAlergenos;
import mx.nutrisaas.planes.service.ReglasAlergenos.Sustancia;
import org.junit.jupiter.api.Test;

class ReglasAlergenosTest {

    private static final ReglasAlergenos REGLAS = new ReglasAlergenos(new AlergenosProperties(Map.of(
            "lactosa", List.of("leche", "yogur", "queso"),
            "nuez", List.of("nuez", "almendra", "cacahuate", "pistache", "avellana"),
            "gluten", List.of("trigo", "pan", "bolillo", "galleta", "pasta", "avena"))));

    private static List<ReglasAlergenos.Aviso> avisos(String sustancia, TipoAlergia tipo, String alimento, String subgrupo) {
        return REGLAS.avisos(List.of(new Sustancia(sustancia, tipo)), alimento, subgrupo);
    }

    @Test
    void lactosaDeberiaMarcarLaLecheDescremadaYElQuesoPanela() {
        assertThat(avisos("Lactosa", TipoAlergia.INTOLERANCIA, "Leche descremada", "Leche descremada"))
                .containsExactly(new ReglasAlergenos.Aviso("Lactosa", TipoAlergia.INTOLERANCIA));
        assertThat(avisos("Lactosa", TipoAlergia.INTOLERANCIA, "Queso panela", "Bajo aporte de grasa")).hasSize(1);
    }

    @Test
    void nuezDeberiaMarcarLasAlmendras() {
        assertThat(avisos("Nuez", TipoAlergia.ALERGIA, "Almendras", "Aceites y grasas con proteína"))
                .containsExactly(new ReglasAlergenos.Aviso("Nuez", TipoAlergia.ALERGIA));
    }

    @Test
    void unaSustanciaSinEntradaEnElDiccionarioMarcaPorElNombreDelAlimento() {
        assertThat(avisos("Fresa", TipoAlergia.ALERGIA, "Fresa", "Frutas")).hasSize(1);
        assertThat(avisos("Fresa", TipoAlergia.ALERGIA, "Manzana", "Frutas")).isEmpty();
    }

    @Test
    void deberiaIgnorarAcentosYMayusculas() {
        assertThat(avisos("LÁCTOSA", TipoAlergia.ALERGIA, "Leche entera", "Leche entera")).hasSize(1);
        assertThat(avisos("  GLUTEN ", TipoAlergia.INTOLERANCIA, "Bolillo sin migajón", "Cereales sin grasa")).hasSize(1);
        assertThat(avisos("Avena", TipoAlergia.ALERGIA, "AVENA EN HOJUELAS", "Cereales")).hasSize(1);
        assertThat(avisos("Brócoli", TipoAlergia.ALERGIA, "Brocoli cocido", "Verduras")).hasSize(1);
    }

    @Test
    void tambienDeberiaMarcarPorElNombreDelSubgrupo() {
        assertThat(avisos("Leche", TipoAlergia.ALERGIA, "Yogur natural", "Leche entera")).hasSize(1);
    }

    @Test
    void noDeberiaMarcarAlimentosSinRelacionNiSustanciasVacias() {
        assertThat(avisos("Lactosa", TipoAlergia.INTOLERANCIA, "Tortilla de maíz", "Cereales sin grasa")).isEmpty();
        assertThat(avisos("   ", TipoAlergia.ALERGIA, "Tortilla de maíz", "Cereales")).isEmpty();
    }

    @Test
    void deberiaDevolverUnAvisoPorCadaSustanciaCoincidente() {
        List<ReglasAlergenos.Aviso> avisos = REGLAS.avisos(
                List.of(new Sustancia("Lactosa", TipoAlergia.INTOLERANCIA), new Sustancia("Nuez", TipoAlergia.ALERGIA)),
                "Queso panela", "Bajo aporte de grasa");

        assertThat(avisos).extracting(ReglasAlergenos.Aviso::sustancia).containsExactly("Lactosa");
    }
}
