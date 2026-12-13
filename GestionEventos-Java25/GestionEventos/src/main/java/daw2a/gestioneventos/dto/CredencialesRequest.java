package daw2a.gestioneventos.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.nio.charset.StandardCharsets;

public record CredencialesRequest(
        @NotBlank @Size(max = 100) String username,
        @NotBlank String password) {

    @AssertTrue(message = "La contraseña no puede superar los 72 bytes en UTF-8")
    public boolean isPasswordDentroDelLimite() {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    @Override
    public String toString() {
        return "CredencialesRequest[username=" + username + "]";
    }
}
