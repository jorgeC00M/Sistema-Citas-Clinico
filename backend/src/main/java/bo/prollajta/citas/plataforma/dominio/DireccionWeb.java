package bo.prollajta.citas.plataforma.dominio;

import bo.prollajta.citas.compartido.Textos;
import java.time.Duration;

/** Parte final del enlace público de la clínica (PLT-04). */
public final class DireccionWeb {

    public static final String FORMATO = "[a-z0-9]+(-[a-z0-9]+)*";
    public static final int MAXIMO = 60;
    public static final Duration ENTRE_CAMBIOS = Duration.ofDays(30);
    public static final Duration REDIRECCION = Duration.ofDays(90);

    private DireccionWeb() {}

    /** "Dr. Juan Pérez" → "dr-juan-perez". */
    public static String sugerir(String nombre) {
        String corto = Textos.paraEnlace(nombre, MAXIMO - 8);
        return corto.length() < 3 ? "clinica" : corto;
    }
}
