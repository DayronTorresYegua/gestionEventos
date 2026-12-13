package daw2a.gestioneventos.exception;

import daw2a.gestioneventos.dto.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler({EventoNoEncontradoException.class, OrganizadorNotFoundException.class})
    public ResponseEntity<ApiError> handleNoEncontrado(
            RuntimeException ex,
            HttpServletRequest request) {

        return error(HttpStatus.NOT_FOUND, ex.getMessage(), request);
    }

    @ExceptionHandler({EventoDuplicadoException.class, UsuarioDuplicadoException.class})
    public ResponseEntity<ApiError> handleDuplicado(
            RuntimeException ex,
            HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleIntegridad(HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, "La operación entra en conflicto con los datos existentes", request);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiError> handleCredencialesInvalidas(HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .body(ApiError.of(HttpStatus.UNAUTHORIZED, "Credenciales inválidas", request.getRequestURI()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidacion(MethodArgumentNotValidException ex, HttpServletRequest request) {
        var campo = ex.getBindingResult().getFieldError();
        String mensaje = campo == null ? "El cuerpo de la petición no es válido" : campo.getDefaultMessage();
        return error(HttpStatus.BAD_REQUEST, mensaje, request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleCuerpoInvalido(HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "El cuerpo de la petición no es un JSON válido", request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleParametroInvalido(HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "El parámetro de la petición no es válido", request);
    }

    private ResponseEntity<ApiError> error(HttpStatus status, String mensaje, HttpServletRequest request) {
        return ResponseEntity.status(status).body(ApiError.of(status, mensaje, request.getRequestURI()));
    }
}
