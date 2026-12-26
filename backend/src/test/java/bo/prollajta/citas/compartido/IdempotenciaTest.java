package bo.prollajta.citas.compartido;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bo.prollajta.citas.compartido.contexto.Contexto;
import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.compartido.contexto.Transacciones;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.compartido.idempotencia.Idempotencia;
import bo.prollajta.pruebas.PruebaIntegracion;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class IdempotenciaTest extends PruebaIntegracion {

    record Peticion(String nombre) {}
    record Resultado(int numero) {}

    @Autowired private Idempotencia idempotencia;
    @Autowired private Transacciones transacciones;
    @Autowired private JdbcClient db;

    private final String clave = UUID.randomUUID().toString();
    private final AtomicInteger veces = new AtomicInteger();

    @Test
    void diezPeticionesIgualesALaVezEjecutanUnaSola() throws Exception {
        try (var hilos = Executors.newVirtualThreadPerTaskExecutor()) {
            var respuestas = hilos.invokeAll(IntStream.range(0, 10)
                    .<Callable<Resultado>>mapToObj(i -> () -> crear(CLINICA_A, "Ana")).toList());
            for (var respuesta : respuestas) {
                assertThat(respuesta.get()).isEqualTo(new Resultado(1));
            }
        }
        assertThat(veces).hasValue(1);
    }

    @Test
    void laMismaClaveEnOtraClinicaEsOtraOperacion() {
        crear(CLINICA_A, "Ana");
        assertThat(crear(CLINICA_B, "Ana")).isEqualTo(new Resultado(2));
    }

    @Test
    void laMismaClaveConOtrosDatosSeRechaza() {
        crear(CLINICA_A, "Ana");
        assertThatThrownBy(() -> crear(CLINICA_A, "Luis"))
                .isInstanceOfSatisfying(ErrorNegocio.class, e -> assertThat(e.codigo()).isEqualTo("CLAVE_REUTILIZADA"));
    }

    @Test
    void siLaOperacionFallaLaClaveQuedaLibre() {
        assertThatThrownBy(() -> transacciones.en(Contexto.de(CLINICA_A, null), () ->
                idempotencia.ejecutar("prueba", clave, new Peticion("Ana"), Resultado.class, () -> {
                    throw new IllegalArgumentException("fallo");
                }))).isInstanceOf(IllegalArgumentException.class);
        assertThat(crear(CLINICA_A, "Ana")).isEqualTo(new Resultado(1));
    }

    @Test
    void laLimpiezaBorraLoVencidoDeTodasLasClinicasYNadaMas() {
        crear(CLINICA_A, "Ana");
        crear(CLINICA_B, "Ana");
        superusuario().sql("update idempotencia set creado_en = now() - interval '25 hours' where clave = ? and organizacion_id = ?")
                .params(clave, CLINICA_A).update();
        db.sql("select limpiar_vencidos()").query((f, n) -> 1).list();
        assertThat(superusuario().sql("select organizacion_id from idempotencia where clave = ?").param(clave)
                .query(UUID.class).list()).containsExactly(CLINICA_B);
    }

    @Test
    void noSePuedeCambiarDeClinicaAMitadDeUnaTransaccion() {
        assertThatThrownBy(() -> transacciones.hacerEn(Contexto.de(CLINICA_A, null),
                () -> ContextoOrganizacion.ejecutar(Contexto.de(CLINICA_B, null), () -> null)))
                .isInstanceOf(IllegalStateException.class);
    }

    private Resultado crear(UUID clinica, String nombre) {
        return transacciones.en(Contexto.de(clinica, null), () -> idempotencia.ejecutar(
                "prueba", clave, new Peticion(nombre), Resultado.class, () -> new Resultado(veces.incrementAndGet())));
    }
}
