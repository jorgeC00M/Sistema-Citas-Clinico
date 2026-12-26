package bo.prollajta.citas;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.base.DescribedPredicate;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.transaction.annotation.Transactional;

/** Los módulos solo usan lo permitido en 00_ARQUITECTURA_DOCKER §3. */
class LimitesModulosTest {

    private static final JavaClasses CLASES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("bo.prollajta.citas");

    @Test
    void modulosSinDependenciasIndebidasNiCiclos() {
        ApplicationModules.of(CitasApplication.class).verify();
    }

    @Test
    void soloElContextoTocaLaConexion() {
        noClasses().that().resideOutsideOfPackage("..compartido.contexto..")
                .should().dependOnClassesThat().haveFullyQualifiedName("javax.sql.DataSource")
                .orShould().dependOnClassesThat().haveFullyQualifiedName("java.sql.Connection")
                .orShould().dependOnClassesThat().haveSimpleName("JdbcTemplate")
                .check(CLASES);
    }

    /** Sin transacción no hay clínica fijada: la consulta no devolvería nada (ROB-03). */
    @Test
    void elSqlDirectoExigeTransaccion() {
        classes().that(new DescribedPredicate<JavaClass>("guardan un JdbcClient") {
                    @Override
                    public boolean test(JavaClass c) {
                        return c.getFields().stream().anyMatch(f -> f.getRawType().getSimpleName().equals("JdbcClient"));
                    }
                })
                .should().beAnnotatedWith(Transactional.class)
                .check(CLASES);
    }

    @Test
    void losControladoresNoUsanLosDatosDirectamente() {
        noClasses().that().resideInAPackage("..web..").and().resideOutsideOfPackage("..compartido..")
                .should().dependOnClassesThat().resideInAPackage("..datos..")
                .check(CLASES);
    }
}
