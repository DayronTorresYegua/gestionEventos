package daw2a.gestioneventos.dto;

import daw2a.gestioneventos.dominio.Rol;

public record UsuarioResponse(Long id, String username, Rol rol) {}
