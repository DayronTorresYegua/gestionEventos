package daw2a.gestioneventos.seguridad;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

final class JwtFiltro extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final JwtServicio jwt;
    private final UserDetailsService usuarios;
    private final AuthenticationEntryPoint entrada;
    private final RequestMatcher rutasPublicas;

    JwtFiltro(JwtServicio jwt, UserDetailsService usuarios, AuthenticationEntryPoint entrada,
              RequestMatcher rutasPublicas) {
        this.jwt = jwt;
        this.usuarios = usuarios;
        this.entrada = entrada;
        this.rutasPublicas = rutasPublicas;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return rutasPublicas.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
            try {
                var token = jwt.validar(header.substring(BEARER.length()));
                var usuario = usuarios.loadUserByUsername(token.username());
                var autenticacion = UsernamePasswordAuthenticationToken.authenticated(
                        usuario, null, usuario.getAuthorities());
                autenticacion.setDetails(token);
                var contexto = SecurityContextHolder.createEmptyContext();
                contexto.setAuthentication(autenticacion);
                SecurityContextHolder.setContext(contexto);
            } catch (JwtException | AuthenticationException | IllegalArgumentException ex) {
                SecurityContextHolder.clearContext();
                entrada.commence(request, response, new BadCredentialsException("Token inválido o revocado", ex));
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
