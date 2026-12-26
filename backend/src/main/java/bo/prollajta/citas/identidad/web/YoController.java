package bo.prollajta.citas.identidad.web;

import bo.prollajta.citas.identidad.aplicacion.ConsultarYo;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class YoController {

    private final ConsultarYo consultar;

    YoController(ConsultarYo consultar) {
        this.consultar = consultar;
    }

    @GetMapping("/api/v1/yo")
    ConsultarYo.Yo yo() {
        return consultar.ejecutar();
    }
}
