package bo.prollajta.pruebas;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Se comporta como el frontend: guarda la cookie y el access token. */
public final class Navegador {

    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final JsonMapper JSON = JsonMapper.shared();

    private final String base;
    private final String ip;
    private String cookie;
    private String token;

    Navegador(String base, String ip) {
        this.base = base;
        this.ip = ip;
    }

    public record Respuesta(int estado, JsonNode cuerpo, HttpResponse<String> cruda) {
        public String codigo() {
            return cuerpo.at("/error/codigo").asString();
        }
    }

    public Respuesta login(String email, String password) {
        return post("/api/v1/auth/login", Map.of("email", email, "password", password));
    }

    public Respuesta renovar() {
        return post("/api/v1/auth/renovar", Map.of());
    }

    public Respuesta post(String ruta, Object cuerpo) {
        return enviar(peticion(ruta).header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(JSON.writeValueAsString(cuerpo))));
    }

    public Respuesta get(String ruta) {
        return enviar(peticion(ruta).GET());
    }

    public String cookie() {
        return cookie;
    }

    public Navegador conCookie(String valor) {
        cookie = valor;
        return this;
    }

    public void cerrarPestana() {
        token = null;
    }

    private HttpRequest.Builder peticion(String ruta) {
        var peticion = HttpRequest.newBuilder(URI.create(base + ruta)).header("X-Forwarded-For", ip);
        if (cookie != null) {
            peticion.header("Cookie", "citas_sesion=" + cookie);
        }
        if (token != null && !ruta.matches("/api/v1/auth/(login|renovar|salir|recuperar|restablecer)")) {
            peticion.header("Authorization", "Bearer " + token);
        }
        return peticion;
    }

    private Respuesta enviar(HttpRequest.Builder peticion) {
        try {
            var cruda = HTTP.send(peticion.build(), BodyHandlers.ofString());
            JsonNode cuerpo = cruda.body().isEmpty() ? JSON.createObjectNode() : JSON.readTree(cruda.body());
            cruda.headers().firstValue("Set-Cookie").ifPresent(c -> cookie = c.substring(c.indexOf('=') + 1, c.indexOf(';')));
            if (cruda.statusCode() == 200 && cuerpo.isObject() && cuerpo.has("token")) {
                token = cuerpo.get("token").asString();
            }
            return new Respuesta(cruda.statusCode(), cuerpo, cruda);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
