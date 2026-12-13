package daw2a.gestioneventos.dominio;

import jakarta.persistence.*;
import lombok.*;

import java.util.List;

@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
@Entity
public class Organizador {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "organizador_seq")
    @SequenceGenerator(name = "organizador_seq", sequenceName = "organizador_seq", allocationSize = 50)
    private Long id;

    @Column(unique = true, nullable = false)
    private String nombre;

    @OneToMany(mappedBy = "organizador")
    private List<Evento> eventos;
}
