package br.ufpi.multaja.usuarios.service;

import br.ufpi.multaja.usuarios.dto.LoginRequest;
import br.ufpi.multaja.usuarios.dto.LoginResponse;
import br.ufpi.multaja.usuarios.exception.CredenciaisInvalidasException;
import br.ufpi.multaja.usuarios.model.Usuario;
import br.ufpi.multaja.usuarios.repository.UsuarioRepository;
import br.ufpi.multaja.usuarios.security.TokenService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UsuarioRepository repository;
    private final PasswordEncoder encoder;
    private final TokenService tokenService;

    public AuthService(UsuarioRepository repository, PasswordEncoder encoder, TokenService tokenService) {
        this.repository = repository;
        this.encoder = encoder;
        this.tokenService = tokenService;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        // Mesma exceção para e-mail inexistente e senha errada: não revela quais e-mails existem
        Usuario usuario = repository.findByEmailIgnoreCase(request.email().trim())
                .filter(u -> encoder.matches(request.senha(), u.getSenha()))
                .orElseThrow(CredenciaisInvalidasException::new);

        TokenService.TokenGerado gerado = tokenService.gerar(usuario);
        return new LoginResponse(gerado.token(), "Bearer", gerado.expiraEm(),
                new LoginResponse.UsuarioInfo(usuario.getId(), usuario.getNome(), usuario.getEmail(),
                        usuario.getPerfil()));
    }
}
