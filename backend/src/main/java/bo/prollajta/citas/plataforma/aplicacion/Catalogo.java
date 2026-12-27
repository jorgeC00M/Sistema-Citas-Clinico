package bo.prollajta.citas.plataforma.aplicacion;

import bo.prollajta.citas.plataforma.datos.CatalogoRepositorio;
import bo.prollajta.citas.plataforma.dominio.Especialidad;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class Catalogo {

    private final CatalogoRepositorio datos;

    Catalogo(CatalogoRepositorio datos) {
        this.datos = datos;
    }

    public List<Especialidad> especialidades() {
        return datos.especialidades();
    }
}
