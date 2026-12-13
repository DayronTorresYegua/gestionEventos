package daw2a.gestioneventos.servicio;

import daw2a.gestioneventos.dominio.Rol;
import daw2a.gestioneventos.dominio.Usuario;
import daw2a.gestioneventos.dto.CredencialesRequest;
import daw2a.gestioneventos.dto.TokenResponse;
import daw2a.gestioneventos.dto.UsuarioResponse;
import daw2a.gestioneventos.exception.UsuarioDuplicadoException;
import daw2a.gestioneventos.repo.UsuarioRepo;
import daw2a.gestioneventos.seguridad.JwtServicio;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthServicio {

    private final UsuarioRepo usuarios;
    private final PasswordEncoder encoder;
    private final AuthenticationManager autenticador;
    private final JwtServicio jwt;

    public AuthServicio(UsuarioRepo usuarios, PasswordEncoder encoder, AuthenticationManager autenticador,
                        JwtServicio jwt) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.autenticador = autenticador;
        this.jwt = jwt;
    }

    public UsuarioResponse registrar(CredencialesRequest credenciales) {
        var usuario = new Usuario(credenciales.username(), encoder.encode(credenciales.password()), Rol.PARTICIPANTE);
        try {
            return respuesta(usuarios.saveAndFlush(usuario));
        } catch (DataIntegrityViolationException ex) {
            throw new UsuarioDuplicadoException(ex);
        }
    }

    public TokenResponse iniciarSesion(CredencialesRequest credenciales) {
        var autenticacion = autenticador.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                credenciales.username(), credenciales.password()));
        return new TokenResponse(jwt.emitir((UserDetails) autenticacion.getPrincipal()), "Bearer");
    }

    public UsuarioResponse obtenerUsuario(String username) {
        return usuarios.findByUsername(username)
                .map(this::respuesta)
                .orElseThrow(() -> new UsernameNotFoundException("Usuario desconocido"));
    }

    public void cerrarSesion(JwtServicio.TokenValidado token) {
        jwt.revocar(token);
    }

    private UsuarioResponse respuesta(Usuario usuario) {
        return new UsuarioResponse(usuario.getId(), usuario.getUsername(), usuario.getRol());
    }
}
