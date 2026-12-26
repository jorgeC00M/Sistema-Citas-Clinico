package bo.prollajta.citas.compartido.cifrado;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * Cifra campos con AES-256-GCM y un llavero versionado (TRV-09, ROB-04). El resultado es
 * {@code k2:base64(iv | cifrado | etiqueta)}: el prefijo dice qué clave usar, lo que permite rotarlas.
 *
 * <p>El valor queda atado a su clínica y a su uso: copiado a otra clínica o a otro campo, no se puede descifrar.
 */
@Component
public class Llavero {

    private static final int BYTES_IV = 12;
    private static final int BITS_ETIQUETA = 128;

    private final Map<String, SecretKeySpec> claves = new HashMap<>();
    private final String activa;
    private final SecureRandom azar = new SecureRandom();

    Llavero(PropiedadesCifrado propiedades) {
        for (String entrada : propiedades.claves().split(",")) {
            String[] partes = entrada.strip().split(":", 2);
            byte[] clave = partes.length == 2 ? Base64.getDecoder().decode(partes[1]) : new byte[0];
            if (!partes[0].matches("[a-z0-9]{1,10}") || clave.length != 32) {
                throw new IllegalStateException("DATA_ENCRYPTION_KEYS: cada clave debe ser id:base64 de 32 bytes");
            }
            if (claves.put(partes[0], new SecretKeySpec(clave, "AES")) != null) {
                throw new IllegalStateException("DATA_ENCRYPTION_KEYS: el identificador " + partes[0] + " está repetido");
            }
        }
        this.activa = propiedades.activa();
        if (!claves.containsKey(activa)) {
            throw new IllegalStateException("DATA_ENCRYPTION_ACTIVE_KEY no está en DATA_ENCRYPTION_KEYS");
        }
    }

    /** @param uso nombre fijo del campo, por ejemplo {@code nota.contenido} */
    public String cifrar(String texto, UUID organizacionId, String uso) {
        byte[] iv = new byte[BYTES_IV];
        azar.nextBytes(iv);
        byte[] cifrado = operar(Cipher.ENCRYPT_MODE, activa, iv, texto.getBytes(StandardCharsets.UTF_8), organizacionId, uso);
        byte[] junto = ByteBuffer.allocate(iv.length + cifrado.length).put(iv).put(cifrado).array();
        return activa + ':' + Base64.getEncoder().encodeToString(junto);
    }

    public String descifrar(String valor, UUID organizacionId, String uso) {
        int corte = valor.indexOf(':');
        if (corte < 0 || !claves.containsKey(valor.substring(0, corte))) {
            throw new IllegalStateException("El valor fue cifrado con una clave que no está en el llavero");
        }
        ByteBuffer datos = ByteBuffer.wrap(Base64.getDecoder().decode(valor.substring(corte + 1)));
        byte[] iv = new byte[BYTES_IV];
        datos.get(iv);
        byte[] cifrado = new byte[datos.remaining()];
        datos.get(cifrado);
        byte[] texto = operar(Cipher.DECRYPT_MODE, valor.substring(0, corte), iv, cifrado, organizacionId, uso);
        return new String(texto, StandardCharsets.UTF_8);
    }

    private byte[] operar(int modo, String clave, byte[] iv, byte[] datos, UUID organizacionId, String uso) {
        try {
            Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
            aes.init(modo, claves.get(clave), new GCMParameterSpec(BITS_ETIQUETA, iv));
            aes.updateAAD((organizacionId + "|" + uso).getBytes(StandardCharsets.UTF_8));
            return aes.doFinal(datos);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo cifrar o descifrar el valor", e);
        }
    }
}
