package bo.prollajta.citas.compartido;

import bo.prollajta.citas.compartido.error.ErrorNegocio;
import com.google.i18n.phonenumbers.NumberParseException;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat;

/** Limpieza de lo que escriben las personas. */
public final class Textos {

    /** Para nombres que aparecen en correos: sin saltos de línea ni etiquetas. */
    public static final String SIN_CONTROL = "[^\\p{Cntrl}<>]*";

    private static final PhoneNumberUtil TELEFONOS = PhoneNumberUtil.getInstance();

    private Textos() {}

    /** Convierte a E.164. Sin prefijo se entiende que es de Bolivia (01 §2). */
    public static String telefono(String escrito) {
        try {
            var numero = TELEFONOS.parse(escrito, "BO");
            if (TELEFONOS.isValidNumber(numero)) {
                return TELEFONOS.format(numero, PhoneNumberFormat.E164);
            }
        } catch (NumberParseException e) {
            // Se responde igual que a un número inexistente.
        }
        throw ErrorNegocio.campo("telefono", "El teléfono no es válido. Ejemplo: 71234567.");
    }

    /** Vacío y espacios equivalen a no haber escrito nada. */
    public static String opcional(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
