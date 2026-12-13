package daw2a.gestioneventos.dto;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
// DTO (de entrada) para la creación o actualización de un evento
public class EventoRequestDTO {
    public interface Creacion extends Default {}

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 255, message = "El nombre no puede superar los 255 caracteres")
    private String nombre;

    @NotNull(groups = Creacion.class, message = "La descripción es obligatoria")
    @Size(max = 255, message = "La descripción no puede superar los 255 caracteres")
    private String descripcion;

    @FutureOrPresent(message = "La fecha no puede ser anterior a hoy")
    private LocalDateTime fechaInicio;

    @FutureOrPresent(message = "La fecha de fin no puede estar en el pasado")
    private LocalDateTime fechaFin;

    @NotNull(message = "El identificador del organizador es obligatorio")
    private Long organizadorId;
}
