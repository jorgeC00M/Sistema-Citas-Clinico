package bo.prollajta.citas.compartido.archivo;

import bo.prollajta.citas.compartido.Ids;
import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Logos, fotos de perfil y comprobantes. No sirve para adjuntos clínicos: esos van cifrados y en otro almacenamiento (TRV-10). */
@Repository
@Transactional(propagation = Propagation.MANDATORY)
public class Archivos {

    public enum Uso {
        FOTO(1, Set.of("image/png", "image/jpeg", "image/webp"), "Sube una imagen PNG, JPG o WebP de hasta 1 MB."),
        LOGO(1, Set.of("image/png", "image/jpeg", "image/webp"), "Sube una imagen PNG, JPG o WebP de hasta 1 MB."),
        COMPROBANTE(5, Set.of("image/png", "image/jpeg", "image/webp", "application/pdf"),
                "Sube una imagen o un PDF de hasta 5 MB.");

        private final int maximoMb;
        private final Set<String> tipos;
        private final String ayuda;

        Uso(int maximoMb, Set<String> tipos, String ayuda) {
            this.maximoMb = maximoMb;
            this.tipos = tipos;
            this.ayuda = ayuda;
        }
    }

    public record Archivo(String tipo, byte[] contenido) {}

    private final JdbcClient db;

    Archivos(JdbcClient db) {
        this.db = db;
    }

    public UUID guardar(Uso uso, byte[] contenido) {
        String tipo = tipoReal(contenido);
        if (contenido.length > uso.maximoMb * 1024 * 1024 || !uso.tipos.contains(tipo)) {
            throw ErrorNegocio.campo("archivo", uso.ayuda);
        }
        UUID id = Ids.nuevo();
        db.sql("insert into archivo (id, organizacion_id, uso, tipo, contenido) values (?, ?, ?, ?, ?)")
                .params(id, ContextoOrganizacion.organizacionObligatoria(), uso.name(), tipo, contenido).update();
        return id;
    }

    public Optional<Archivo> leer(UUID id, Uso uso) {
        return db.sql("select tipo, contenido from archivo where id = ? and organizacion_id = ? and uso = ?")
                .params(id, ContextoOrganizacion.organizacionObligatoria(), uso.name())
                .query((f, n) -> new Archivo(f.getString(1), f.getBytes(2))).optional();
    }

    public void borrar(UUID id) {
        db.sql("delete from archivo where id = ? and organizacion_id = ?")
                .params(id, ContextoOrganizacion.organizacionObligatoria()).update();
    }

    /** Se mira el contenido: el nombre y el tipo que envía el navegador se pueden falsificar. */
    private static String tipoReal(byte[] c) {
        String inicio = new String(c, 0, Math.min(c.length, 12), StandardCharsets.ISO_8859_1);
        if (inicio.startsWith("\u0089PNG\r\n\u001a\n")) {
            return "image/png";
        }
        if (inicio.startsWith("\u00ff\u00d8\u00ff")) {
            return "image/jpeg";
        }
        if (inicio.startsWith("RIFF") && inicio.endsWith("WEBP")) {
            return "image/webp";
        }
        return inicio.startsWith("%PDF-") ? "application/pdf" : "";
    }
}
