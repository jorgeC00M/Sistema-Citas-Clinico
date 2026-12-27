package bo.prollajta.citas.plataforma.dominio;

import java.text.Normalizer;
import java.time.Duration;
import java.util.Locale;

/** Parte final del enlace público de la clínica (PLT-04). */
public final class DireccionWeb {

    public static final String FORMATO = "[a-z0-9]+(-[a-z0-9]+)*";
    public static final int MAXIMO = 60;
    public static final Duration ENTRE_CAMBIOS = Duration.ofDays(30);
    public static final Duration REDIRECCION = Duration.ofDays(90);

    private DireccionWeb() {}

    /** "Dr. Juan Pérez" → "dr-juan-perez". */
    public static String sugerir(String nombre) {
        String limpio = Normalizer.normalize(nombre, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        String corto = limpio.substring(0, Math.min(limpio.length(), MAXIMO - 8)).replaceAll("-$", "");
        return corto.length() < 3 ? "clinica" : corto;
    }
}
