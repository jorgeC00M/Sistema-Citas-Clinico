package bo.prollajta.citas.compartido.web;

import bo.prollajta.citas.compartido.archivo.Archivos.Archivo;
import java.io.IOException;
import java.io.UncheckedIOException;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

/** Archivos que entran y salen por la API. */
public final class Descarga {

    private Descarga() {}

    /** Como adjunto: aunque alguien abra el enlace directamente, el navegador no lo ejecuta. */
    public static ResponseEntity<byte[]> de(Archivo archivo) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(archivo.tipo()))
                .header("Content-Disposition", "attachment").cacheControl(CacheControl.noStore()).body(archivo.contenido());
    }

    public static byte[] bytes(MultipartFile archivo) {
        try {
            return archivo.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
