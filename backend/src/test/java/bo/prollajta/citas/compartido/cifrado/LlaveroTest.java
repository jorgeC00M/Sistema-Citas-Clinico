package bo.prollajta.citas.compartido.cifrado;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.util.Arrays;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LlaveroTest {

    private static final UUID A = UUID.randomUUID();
    private static final UUID B = UUID.randomUUID();
    private static final String K1 = "k1:" + clave(1);
    private static final String K2 = "k2:" + clave(2);

    @Test
    void cifraConLaActivaYDescifraLoAnteriorTrasRotar() {
        String viejo = llavero(K1, "k1").cifrar("alergia a penicilina ñ", A, "nota");
        Llavero rotado = llavero(K1 + "," + K2, "k2");

        assertThat(viejo).startsWith("k1:").doesNotContain("alergia");
        assertThat(rotado.descifrar(viejo, A, "nota")).isEqualTo("alergia a penicilina ñ");
        assertThat(rotado.cifrar("x", A, "nota")).startsWith("k2:");
    }

    @Test
    void elMismoTextoNuncaSeCifraIgual() {
        Llavero llavero = llavero(K1, "k1");
        assertThat(llavero.cifrar("x", A, "nota")).isNotEqualTo(llavero.cifrar("x", A, "nota"));
    }

    @Test
    void noSirveEnOtraClinicaNiEnOtroCampoNiAlterado() {
        Llavero llavero = llavero(K1, "k1");
        String valor = llavero.cifrar("x", A, "nota");
        byte[] bytes = Base64.getDecoder().decode(valor.substring(3));
        bytes[bytes.length - 1] ^= 1;

        assertThatIllegalStateException().isThrownBy(() -> llavero.descifrar(valor, B, "nota"));
        assertThatIllegalStateException().isThrownBy(() -> llavero.descifrar(valor, A, "diagnostico"));
        assertThatIllegalStateException().isThrownBy(
                () -> llavero.descifrar("k1:" + Base64.getEncoder().encodeToString(bytes), A, "nota"));
        assertThatIllegalStateException().isThrownBy(() -> llavero(K2, "k2").descifrar(valor, A, "nota"));
    }

    @Test
    void rechazaUnLlaveroMalConfigurado() {
        assertThatIllegalStateException().isThrownBy(() -> llavero("k1:YWJj", "k1"));
        assertThatIllegalStateException().isThrownBy(() -> llavero(K1, "k2"));
        assertThatIllegalStateException().isThrownBy(() -> llavero(K1 + "," + K1, "k1"));
    }

    private static Llavero llavero(String claves, String activa) {
        return new Llavero(new PropiedadesCifrado(claves, activa));
    }

    private static String clave(int relleno) {
        byte[] bytes = new byte[32];
        Arrays.fill(bytes, (byte) relleno);
        return Base64.getEncoder().encodeToString(bytes);
    }
}
