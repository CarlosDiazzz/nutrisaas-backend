package mx.nutrisaas.admin;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import mx.nutrisaas.admin.muestra.ClaseQueViolaLaRegla;
import org.junit.jupiter.api.Test;

/**
 * El administrador de la plataforma <b>nunca ve datos clínicos ni personales de pacientes</b>. Estas reglas lo garantizan
 * en el diseño: el módulo {@code admin} no puede depender de los módulos clínicos ni de repositorios ajenos; sus conteos
 * salen de consultas de agregación propias ({@code count(*)}).
 */
@AnalyzeClasses(packages = "mx.nutrisaas", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquitecturaAdminTest {

    private static final String[] MODULOS_CLINICOS = {
        "mx.nutrisaas.paciente..",
        "mx.nutrisaas.consulta..",
        "mx.nutrisaas.planes..",
        "mx.nutrisaas.progreso..",
        "mx.nutrisaas.agenda..",
        "mx.nutrisaas.apppaciente..",
        "mx.nutrisaas.invitaciones..",
        "mx.nutrisaas.notificaciones..",
        "mx.nutrisaas.catalogo..",
        "mx.nutrisaas.calculos..",
        "mx.nutrisaas.inicio.."
    };

    static final ArchRule REGLA_SIN_MODULOS_CLINICOS = noClasses()
            .that()
            .resideInAPackage("mx.nutrisaas.admin..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(MODULOS_CLINICOS)
            .because("el administrador no ve pacientes, expedientes, consultas, planes ni registros");

    @ArchTest
    static final ArchRule el_modulo_admin_no_depende_de_los_modulos_clinicos = REGLA_SIN_MODULOS_CLINICOS;

    @ArchTest
    static final ArchRule el_modulo_admin_no_usa_repositorios_de_otros_modulos = noClasses()
            .that()
            .resideInAPackage("mx.nutrisaas.admin..")
            .should()
            .dependOnClassesThat(
                    com.tngtech.archunit.base.DescribedPredicate.describe(
                            "son un repositorio de otro módulo",
                            clase -> clase.getPackageName().contains(".repository")
                                    && !clase.getPackageName().startsWith("mx.nutrisaas.admin")
                                    && clase.getPackageName().startsWith("mx.nutrisaas.")));

    @ArchTest
    static final ArchRule los_controladores_del_administrador_no_usan_repositorios = noClasses()
            .that()
            .resideInAPackage("mx.nutrisaas.admin.controller..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..repository..");

    @Test
    void laReglaDeberiaDetectarUnaDependenciaProhibida() {
        JavaClasses clases = new ClassFileImporter().importClasses(ClaseQueViolaLaRegla.class);

        assertThatThrownBy(() -> REGLA_SIN_MODULOS_CLINICOS.check(clases))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("PacienteRepository");
    }

    @Test
    void elModuloAdminExisteEnElAnalisis() {
        JavaClasses clases = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("mx.nutrisaas.admin");

        assertThat(clases.stream().filter(c -> c.getSimpleName().equals("ConsultoriosAdminServiceImpl")).count()).isEqualTo(1);
        assertThat(clases.size()).as("clases del módulo admin analizadas").isGreaterThan(20);
    }
}
