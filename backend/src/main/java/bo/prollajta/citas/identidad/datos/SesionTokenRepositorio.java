package bo.prollajta.citas.identidad.datos;

import bo.prollajta.citas.identidad.dominio.SesionToken;
import org.springframework.data.repository.Repository;

public interface SesionTokenRepositorio extends Repository<SesionToken, byte[]> {

    SesionToken save(SesionToken token);
}
