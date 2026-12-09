package br.ufpi.multaja.usuarios.dto;

import br.ufpi.multaja.usuarios.model.Perfil;

import java.time.Instant;

public record LoginResponse(String token, String tipo, Instant expiraEm, UsuarioInfo usuario) {

    public record UsuarioInfo(Long id, String nome, String email, Perfil perfil) {
    }
}
