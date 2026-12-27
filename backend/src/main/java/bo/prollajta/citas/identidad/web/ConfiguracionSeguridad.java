package bo.prollajta.citas.identidad.web;

import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.compartido.error.RespuestaError;
import bo.prollajta.citas.identidad.aplicacion.EstadoAcceso;
import bo.prollajta.citas.identidad.aplicacion.PropiedadesAcceso;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
class ConfiguracionSeguridad {

    @Bean
    SecurityFilterChain seguridad(HttpSecurity http, EstadoAcceso estado, JsonMapper json, @Value("${app.url}") String appUrl)
            throws Exception {
        AuthenticationEntryPoint sinSesion = (p, r, e) -> RespuestaError.escribir(r, json, ErrorNegocio.sesionVencida());
        AccessDeniedHandler sinPermiso = (p, r, e) -> RespuestaError.escribir(
                r, json, new ErrorNegocio(HttpStatus.FORBIDDEN, "SIN_PERMISO", "No tienes permiso para hacer esto."));
        return http
                // Sin CSRF: el access token va en una cabecera y la cookie de renovación es SameSite=Strict (01 §4).
                .csrf(AbstractHttpConfigurer::disable)
                .cors(c -> c.configurationSource(soloDesde(appUrl)))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/api/v1/auth/login", "/api/v1/auth/renovar", "/api/v1/auth/salir",
                                "/api/v1/auth/recuperar", "/api/v1/auth/restablecer", "/api/v1/auth/registro",
                                "/api/v1/auth/verificar", "/api/v1/auth/invitacion", "/api/v1/auth/invitacion/aceptar",
                                "/api/v1/catalogos/especialidades").permitAll()
                        .requestMatchers("/actuator/health/liveness", "/actuator/health/readiness").permitAll()
                        .requestMatchers("/api/docs", "/api/docs.yaml").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o
                        .jwt(j -> j.jwtAuthenticationConverter(roles()))
                        .authenticationEntryPoint(sinSesion).accessDeniedHandler(sinPermiso))
                .exceptionHandling(e -> e.authenticationEntryPoint(sinSesion).accessDeniedHandler(sinPermiso))
                .addFilterAfter(new FiltroAcceso(estado, json), BearerTokenAuthenticationFilter.class)
                .build();
    }

    @Bean
    JwtEncoder jwtEncoder(PropiedadesAcceso propiedades) {
        return NimbusJwtEncoder.withSecretKey(clave(propiedades)).algorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    JwtDecoder jwtDecoder(PropiedadesAcceso propiedades) {
        var decoder = NimbusJwtDecoder.withSecretKey(clave(propiedades)).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("prollajta-citas"));
        return decoder;
    }

    private static SecretKey clave(PropiedadesAcceso propiedades) {
        byte[] secreto = propiedades.jwtSecreto().getBytes(StandardCharsets.UTF_8);
        if (secreto.length < 32) {
            throw new IllegalStateException("JWT_ACCESS_SECRET debe tener al menos 32 caracteres");
        }
        return new SecretKeySpec(secreto, "HmacSHA256");
    }

    private static JwtAuthenticationConverter roles() {
        var roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("roles");
        roles.setAuthorityPrefix("ROLE_");
        var conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(roles);
        return conversor;
    }

    private static UrlBasedCorsConfigurationSource soloDesde(String appUrl) {
        var cors = new CorsConfiguration();
        cors.setAllowedOrigins(List.of(appUrl));
        cors.setAllowedMethods(List.of("GET", "POST", "PATCH", "PUT", "DELETE"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "Idempotency-Key", "If-Match"));
        cors.setAllowCredentials(true);
        var fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration("/api/**", cors);
        return fuente;
    }
}
