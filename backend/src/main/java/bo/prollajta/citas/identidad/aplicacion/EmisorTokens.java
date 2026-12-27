package bo.prollajta.citas.identidad.aplicacion;

import bo.prollajta.citas.identidad.dominio.Membresia;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/** Access token de 15 minutos (USR-01, USR-03). */
@Component
class EmisorTokens {

    static final String EMISOR = "prollajta-citas";
    static final Duration DURACION = Duration.ofMinutes(15);

    private final JwtEncoder jwt;
    private final Clock reloj;

    EmisorTokens(JwtEncoder jwt, Clock reloj) {
        this.jwt = jwt;
        this.reloj = reloj;
    }

    /**
     * @param membresia nula mientras no se elige una clínica
     * @param superadmin solo tiene efecto sin clínica: nunca se mezclan los dos accesos
     */
    AccesoEmitido emitir(UUID usuarioId, UUID sesionId, Membresia membresia, boolean superadmin) {
        Instant ahora = reloj.instant();
        var datos = JwtClaimsSet.builder()
                .issuer(EMISOR)
                .subject(usuarioId.toString())
                .issuedAt(ahora)
                .expiresAt(ahora.plus(DURACION))
                .claim("sid", sesionId.toString());
        if (membresia != null) {
            datos.claim("organizacionId", membresia.organizacionId().toString())
                    .claim("roles", membresia.roles().stream().map(Enum::name).toList())
                    .claim("permisosVersion", membresia.permisosVersion());
        } else if (superadmin) {
            datos.claim("roles", List.of("SUPERADMIN"));
        }
        var cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwt.encode(JwtEncoderParameters.from(cabecera, datos.build())).getTokenValue();
        return new AccesoEmitido(token, ahora.plus(DURACION));
    }
}
