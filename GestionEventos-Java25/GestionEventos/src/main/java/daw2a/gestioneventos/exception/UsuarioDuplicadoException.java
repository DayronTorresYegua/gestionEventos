package daw2a.gestioneventos.exception;

public class UsuarioDuplicadoException extends RuntimeException {
    public UsuarioDuplicadoException(Throwable cause) {
        super("El nombre de usuario ya está registrado", cause);
    }
}
