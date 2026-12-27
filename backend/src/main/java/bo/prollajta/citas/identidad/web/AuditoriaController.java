package bo.prollajta.citas.identidad.web;

import bo.prollajta.citas.identidad.aplicacion.ConsultarAuditoria;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AuditoriaController {

    private final ConsultarAuditoria consultar;

    AuditoriaController(ConsultarAuditoria consultar) {
        this.consultar = consultar;
    }

    @GetMapping("/api/v1/auditoria")
    @PreAuthorize("@permisos.tiene('auditoria.ver')")
    ConsultarAuditoria.PaginaAuditoria verAuditoria(@RequestParam(required = false) String cursor) {
        return consultar.ejecutar(cursor);
    }
}
