package daw2a.gestioneventos.web;

import daw2a.gestioneventos.dto.CredencialesRequest;
import daw2a.gestioneventos.dto.TokenResponse;
import daw2a.gestioneventos.dto.UsuarioResponse;
import daw2a.gestioneventos.seguridad.JwtServicio;
import daw2a.gestioneventos.servicio.AuthServicio;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthControlador {

    private final AuthServicio auth;

    public AuthControlador(AuthServicio auth) {
        this.auth = auth;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse register(@Valid @RequestBody CredencialesRequest credenciales) {
        return auth.registrar(credenciales);
    }

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody CredencialesRequest credenciales) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(auth.iniciarSesion(credenciales));
    }

    @GetMapping("/me")
    public UsuarioResponse me(Authentication autenticacion) {
        return auth.obtenerUsuario(autenticacion.getName());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(Authentication autenticacion) {
        auth.cerrarSesion((JwtServicio.TokenValidado) autenticacion.getDetails());
    }
}
