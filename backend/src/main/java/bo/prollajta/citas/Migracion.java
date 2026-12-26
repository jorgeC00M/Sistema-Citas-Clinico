package bo.prollajta.citas;

import org.flywaydb.core.Flyway;

/** Aplica las migraciones y termina: {@code java -jar citas.jar migrar}. No necesita ningún otro secreto. */
final class Migracion {

    private Migracion() {}

    static void ejecutar() {
        Flyway.configure()
                .dataSource(variable("SPRING_DATASOURCE_URL"), variable("FLYWAY_USER"), variable("FLYWAY_PASSWORD"))
                .locations("classpath:db/migration")
                .load()
                .migrate();
    }

    private static String variable(String nombre) {
        String valor = System.getenv(nombre);
        if (valor == null || valor.isBlank()) {
            throw new IllegalStateException("Falta la variable " + nombre);
        }
        return valor;
    }
}
