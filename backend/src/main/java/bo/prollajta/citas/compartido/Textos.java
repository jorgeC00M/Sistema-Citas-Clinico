package bo.prollajta.citas.compartido;

import bo.prollajta.citas.compartido.error.ErrorNegocio;
import com.google.i18n.phonenumbers.NumberParseException;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat;
import java.text.Normalizer;
import java.util.Locale;

/** Limpieza de lo que escriben las personas. */
public final class Textos {

    /** Para nombres que aparecen en correos: sin saltos de línea ni etiquetas. */
    public static final String SIN_CONTROL = "[^\\p{Cntrl}<>]*";

    private static final PhoneNumberUtil TELEFONOS = PhoneNumberUtil.getInstance();

    private Textos() {}

    /** Convierte a E.164. Sin prefijo se entiende que es de Bolivia (01 §2). */
    public static String telefono(String escrito) {
        return telefono("telefono", escrito);
    }

    /** @param campo nombre del campo, para marcarlo en el formulario */
    public static String telefono(String campo, String escrito) {
        try {
            var numero = TELEFONOS.parse(escrito, "BO");
            if (TELEFONOS.isValidNumber(numero)) {
                return TELEFONOS.format(numero, PhoneNumberFormat.E164);
            }
        } catch (NumberParseException e) {
            // Se responde igual que a un número inexistente.
        }
        throw ErrorNegocio.campo(campo, "El teléfono no es válido. Ejemplo: 71234567.");
    }

    /** "Dr. Juan Pérez" → "dr-juan-perez". */
    public static String paraEnlace(String nombre, int maximo) {
        String limpio = sinAcentos(nombre).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        return limpio.substring(0, Math.min(limpio.length(), maximo)).replaceAll("-$", "");
    }

    /** En minúsculas y sin acentos, para comparar. */
    public static String sinAcentos(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    /** Vacío y espacios equivalen a no haber escrito nada. */
    public static String opcional(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
