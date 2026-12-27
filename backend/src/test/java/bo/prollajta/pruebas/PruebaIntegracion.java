package bo.prollajta.pruebas;

import bo.prollajta.citas.CitasApplication;
import java.nio.file.Path;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/** El sistema completo sobre PostgreSQL real, con los mismos roles que en producción. */
@SpringBootTest(classes = CitasApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("dev")
@Import(DoblesDePrueba.class)
public abstract class PruebaIntegracion {

    public static final UUID CLINICA_A = UUID.fromString("0a000000-0000-7000-8000-000000000001");
    public static final UUID CLINICA_B = UUID.fromString("0b000000-0000-7000-8000-000000000001");
    protected static final String PASSWORD = "clave-de-prueba-larga";

    private static final AtomicInteger IPS = new AtomicInteger(1);
    private static final Argon2PasswordEncoder RAPIDO = new Argon2PasswordEncoder(16, 32, 1, 64, 1);
    private static final PostgreSQLContainer BD = new PostgreSQLContainer("postgres:18")
            .withDatabaseName("citas")
            .withEnv("MIGRACION_PASSWORD", "migracion-local")
            .withEnv("APP_PASSWORD", "app-local")
            .withCopyFileToContainer(
                    MountableFile.forHostPath(Path.of("../infra/docker/postgres/init/01_roles.sh"), 0755),
                    "/docker-entrypoint-initdb.d/01_roles.sh")
            .waitingFor(Wait.forLogMessage(".*database system is ready to accept connections.*\\n", 2));

    static {
        BD.start();
    }

    @DynamicPropertySource
    static void conexion(DynamicPropertyRegistry propiedades) {
        propiedades.add("SPRING_DATASOURCE_URL", BD::getJdbcUrl);
        propiedades.add("app.acceso.ingresos-por-ip", () -> 30); // El de producción; en desarrollo es más alto.
    }

    @LocalServerPort
    private int puerto;

    @Autowired
    protected DoblesDePrueba.RelojDePrueba reloj;

    @Autowired
    protected DoblesDePrueba.CorreosDePrueba correos;

    @BeforeEach
    void limpiar() {
        reloj.reiniciar();
        correos.vaciar();
    }

    /** Superusuario: solo para preparar datos y comprobar resultados saltándose RLS. */
    protected static JdbcClient superusuario() {
        return JdbcClient.create((DataSource) new DriverManagerDataSource(BD.getJdbcUrl(), BD.getUsername(), BD.getPassword()));
    }

    /** Cada navegador llega desde otra IP, como si fuera otra persona. */
    protected Navegador navegador() {
        int n = IPS.getAndIncrement();
        return new Navegador("http://localhost:" + puerto, "203.0." + (n / 250 % 250) + "." + (n % 250 + 1));
    }

    protected Persona crearUsuario(UUID... clinicas) {
        UUID id = UUID.randomUUID();
        String email = id + "@prueba.test";
        superusuario().sql("insert into usuario (id, email, nombre, apellido, password_hash) values (?, ?, 'Prueba', 'Prueba', ?)")
                .params(id, email, RAPIDO.encode(PASSWORD)).update();
        for (UUID clinica : clinicas) {
            superusuario().sql("insert into membresia (usuario_id, organizacion_id, roles, estado) values (?, ?, '{RECEPCION}', 'ACTIVO')")
                    .params(id, clinica).update();
        }
        return new Persona(id, email);
    }

    /** @param roles por ejemplo "ADMIN,PROFESIONAL" */
    protected Persona crearMiembro(UUID clinica, String roles) {
        Persona persona = crearUsuario();
        superusuario().sql("insert into membresia (usuario_id, organizacion_id, roles, estado) values (?, ?, string_to_array(?, ','), 'ACTIVO')")
                .params(persona.id(), clinica, roles).update();
        return persona;
    }

    /** Clínica propia de la prueba, para cambiar su estado sin afectar a las demás. */
    protected UUID crearClinica(String plan, String estado, Duration vence) {
        UUID id = UUID.randomUUID();
        superusuario().sql("insert into organizacion (id, nombre, slug, tipo, perfil, especialidad, ciudad, telefono, email) values (?, 'Clínica de prueba', ?, 'CLINICA', 'MEDICO', 'PEDIATRIA', 'Oruro', '+59171234567', ?)")
                .params(id, "c-" + id, correoDe(id)).update();
        superusuario().sql("insert into configuracion_organizacion (organizacion_id) values (?)").param(id).update();
        superusuario().sql("insert into sede (id, organizacion_id, nombre, ciudad, departamento) values (uuidv7(), ?, 'Sede principal', 'Oruro', 'ORURO')").param(id).update();
        superusuario().sql("insert into suscripcion (organizacion_id, plan, estado, inicio, fin) values (?, ?, ?, now(), ?)")
                .params(id, plan, estado, vence == null ? null : OffsetDateTime.now().plus(vence)).update();
        return id;
    }

    protected static String correoDe(UUID clinica) {
        return "clinica-" + clinica + "@prueba.test";
    }

    protected Navegador entrarComoSoporte() {
        Navegador navegador = navegador();
        if (navegador.login("soporte@prollajta.test", "prueba-local-2027").estado() != 200) {
            throw new AssertionError("No se pudo entrar como superadministrador");
        }
        return navegador;
    }

    protected static <T> List<T> aLaVez(List<Callable<T>> tareas) throws Exception {
        try (var hilos = Executors.newVirtualThreadPerTaskExecutor()) {
            return hilos.invokeAll(tareas).stream().map(f -> f.resultNow()).toList();
        }
    }

    protected Navegador entrar(Persona persona) {
        Navegador navegador = navegador();
        if (navegador.login(persona.email(), PASSWORD).estado() != 200) {
            throw new AssertionError("No se pudo entrar");
        }
        return navegador;
    }

    public record Persona(UUID id, String email) {}
}
