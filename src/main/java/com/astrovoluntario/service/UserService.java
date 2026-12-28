package com.astrovoluntario.service;

import com.astrovoluntario.config.JwtService;
import com.astrovoluntario.dto.AuthRequestDTO;
import com.astrovoluntario.dto.AuthResponseDTO;
import com.astrovoluntario.dto.PaginaDTO;
import com.astrovoluntario.dto.UserRequestDTO;
import com.astrovoluntario.dto.UserResponseDTO;
import com.astrovoluntario.entity.Papel;
import com.astrovoluntario.entity.User;
import com.astrovoluntario.exception.EmailJaCadastradoException;
import com.astrovoluntario.exception.ErroDeBanco;
import com.astrovoluntario.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Transactional
    public UserResponseDTO register(UserRequestDTO request) {
        return criarConta(request, Papel.VOLUNTARIO);
    }

    @Transactional
    public UserResponseDTO registerAdmin(UserRequestDTO request) {
        return criarConta(request, Papel.ADMIN);
    }

    @Transactional
    public UserResponseDTO registerOng(UserRequestDTO request) {
        return criarConta(request, Papel.ONG);
    }

    UserResponseDTO criarConta(UserRequestDTO request, Papel role) {
        //Contas novas são sempre gravadas em minúsculas
        String email = request.getEmail().toLowerCase(Locale.ROOT);

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new EmailJaCadastradoException();
        }

        //Cria o usuário com senha criptografada
        User user = User.builder()
                .nome(request.getNome())
                .email(email)
                .senha(passwordEncoder.encode(request.getSenha()))
                .role(role)
                .build();

        try {
            return toResponse(userRepository.saveAndFlush(user));
        } catch (DataIntegrityViolationException e) {
            //Outro cadastro com o mesmo email foi gravado depois da checagem acima
            throw ErroDeBanco.duplicidade(e) ? new EmailJaCadastradoException() : e;
        }
    }

    public PaginaDTO<UserResponseDTO> listar(int pagina, int tamanho) {
        return PaginaDTO.de(userRepository.findAll(PageRequest.of(pagina, tamanho, Sort.by("id")))
                .map(this::toResponse));
    }

    public AuthResponseDTO login(AuthRequestDTO authRequest) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(authRequest.getEmail(), authRequest.getSenha()));

        //Email como está gravado, que pode diferir em maiúsculas do digitado
        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new BadCredentialsException("Conta removida durante o login"));

        return new AuthResponseDTO(jwtService.generateToken(user.getEmail()), user.getEmail(), user.getNome());
    }

    private UserResponseDTO toResponse(User user) {
        return new UserResponseDTO(user.getId(), user.getNome(), user.getEmail());
    }
}
