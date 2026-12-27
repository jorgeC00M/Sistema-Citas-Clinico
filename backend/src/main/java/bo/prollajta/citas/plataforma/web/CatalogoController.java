package bo.prollajta.citas.plataforma.web;

import bo.prollajta.citas.plataforma.aplicacion.Catalogo;
import bo.prollajta.citas.plataforma.dominio.Especialidad;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Público: hace falta en el registro. */
@RestController
class CatalogoController {

    private final Catalogo catalogo;

    CatalogoController(Catalogo catalogo) {
        this.catalogo = catalogo;
    }

    @GetMapping("/api/v1/catalogos/especialidades")
    List<Especialidad> especialidades() {
        return catalogo.especialidades();
    }
}
