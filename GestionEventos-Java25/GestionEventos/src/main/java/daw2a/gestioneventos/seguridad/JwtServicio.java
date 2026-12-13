package daw2a.gestioneventos.seguridad;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class JwtServicio {

    private final SecretKey clave;
    private final Duration duracion;
    private final JwtParser parser;
    private final ConcurrentMap<String, Instant> revocados = new ConcurrentHashMap<>();

    public JwtServicio(@Value("${app.jwt.secret:}") String secreto,
                       @Value("${app.jwt.ttl:PT15M}") Duration duracion,
                       Environment environment) {
        if (secreto.isBlank() && environment.matchesProfiles("prod")) {
            throw new IllegalStateException("Configura APP_JWT_SECRET en producción");
        }
        if (duracion.compareTo(Duration.ofSeconds(1)) < 0) {
            throw new IllegalArgumentException("La duración del JWT debe ser de al menos un segundo");
        }

        if (secreto.isBlank()) {
            clave = Jwts.SIG.HS256.key().build();
        } else {
            byte[] bytes = Decoders.BASE64.decode(secreto);
            if (bytes.length < 32) {
                throw new IllegalArgumentException("APP_JWT_SECRET debe contener al menos 32 bytes codificados en Base64");
            }
            clave = new SecretKeySpec(bytes, "HmacSHA256");
        }
        this.duracion = duracion;
        parser = Jwts.parser().verifyWith(clave).build();
    }

    public String emitir(UserDetails usuario) {
        Instant ahora = Instant.now();
        return Jwts.builder()
                .subject(usuario.getUsername())
                .claim("roles", usuario.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .map(autoridad -> autoridad.substring("ROLE_".length()))
                        .toList())
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(ahora.plus(duracion)))
                .id(UUID.randomUUID().toString())
                .signWith(clave, Jwts.SIG.HS256)
                .compact();
    }

    TokenValidado validar(String token) {
        var firmado = parser.parseSignedClaims(token);
        if (!Jwts.SIG.HS256.getId().equals(firmado.getHeader().getAlgorithm())) {
            throw new JwtException("Algoritmo de firma inesperado");
        }
        Claims claims = firmado.getPayload();
        String username = claims.getSubject();
        String id = claims.getId();
        Date expiracion = claims.getExpiration();
        if (!StringUtils.hasText(username) || !StringUtils.hasText(id)
                || expiracion == null || !expiracion.toInstant().isAfter(Instant.now())
                || revocados.containsKey(id)) {
            throw new JwtException("Token inválido o revocado");
        }
        return new TokenValidado(username, id, expiracion.toInstant());
    }

    public void revocar(TokenValidado token) {
        revocados.put(token.id(), token.expiracion());
    }

    @Scheduled(fixedDelay = 60_000)
    void limpiarRevocadosCaducados() {
        Instant ahora = Instant.now();
        revocados.values().removeIf(expiracion -> !expiracion.isAfter(ahora));
    }

    public record TokenValidado(String username, String id, Instant expiracion) {}
}
