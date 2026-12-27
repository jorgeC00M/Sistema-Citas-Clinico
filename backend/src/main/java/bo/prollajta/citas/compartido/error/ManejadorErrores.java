package bo.prollajta.citas.compartido.error;

import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Todas las respuestas de error salen con el formato de TRV-03 y sin detalles técnicos. */
@RestControllerAdvice
class ManejadorErrores extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ManejadorErrores.class);

    @ExceptionHandler
    ResponseEntity<RespuestaError> negocio(ErrorNegocio e) {
        return ResponseEntity.status(e.estado()).body(RespuestaError.de(e.codigo(), e.getMessage(), e.detalles()));
    }

    @ExceptionHandler
    ResponseEntity<RespuestaError> versionDistinta(OptimisticLockingFailureException e) {
        return responder(HttpStatus.CONFLICT, "VERSION_DISTINTA", "Otra persona cambió estos datos. Vuelve a cargarlos.");
    }

    /** Dos personas hicieron lo mismo a la vez y una restricción de la base detuvo a la segunda. */
    @ExceptionHandler
    ResponseEntity<RespuestaError> choque(DataIntegrityViolationException e) {
        log.warn("Una restricción de la base rechazó un cambio: {}", e.getClass().getSimpleName());
        return responder(HttpStatus.CONFLICT, "CAMBIO_SIMULTANEO", "Otra persona hizo un cambio al mismo tiempo. Intenta de nuevo.");
    }

    @ExceptionHandler
    ResponseEntity<RespuestaError> sinPermiso(AccessDeniedException e) {
        return responder(HttpStatus.FORBIDDEN, "SIN_PERMISO", "No tienes permiso para hacer esto.");
    }

    @ExceptionHandler
    ResponseEntity<RespuestaError> inesperado(Exception e) {
        // Solo el tipo y el lugar: el mensaje puede incluir valores escritos por el usuario o filas de la base.
        var origen = e.getStackTrace().length > 0 ? e.getStackTrace()[0] : null;
        log.error("Error no previsto: {} en {}", e.getClass().getName(), origen);
        log.debug("Detalle del error", e);
        return responder(HttpStatus.INTERNAL_SERVER_ERROR, "ERROR_INTERNO", "Algo falló de nuestro lado. Intenta de nuevo.");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e, HttpHeaders cabeceras, HttpStatusCode estado, WebRequest peticion) {
        Map<String, Object> campos = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors().forEach(f -> campos.putIfAbsent(f.getField(), f.getDefaultMessage()));
        return ResponseEntity.badRequest().body(RespuestaError.de("DATOS_INVALIDOS", "Revisa los datos marcados.", campos));
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception e, Object cuerpo, HttpHeaders cabeceras, HttpStatusCode estado, WebRequest peticion) {
        var error = switch (estado.value()) {
            case 404 -> RespuestaError.de("NO_ENCONTRADO", "No encontrado.", Map.of());
            case 413 -> RespuestaError.de("ARCHIVO_MUY_GRANDE", "El archivo es muy grande.", Map.of());
            case 405 -> RespuestaError.de("METODO_NO_PERMITIDO", "Operación no permitida.", Map.of());
            default -> RespuestaError.de("PETICION_INVALIDA", "No se pudo entender la petición.", Map.of());
        };
        return ResponseEntity.status(estado).headers(cabeceras).body(error);
    }

    private static ResponseEntity<RespuestaError> responder(HttpStatus estado, String codigo, String mensaje) {
        return ResponseEntity.status(estado).body(RespuestaError.de(codigo, mensaje, Map.of()));
    }
}
