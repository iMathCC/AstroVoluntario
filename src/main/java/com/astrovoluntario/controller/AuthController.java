package com.astrovoluntario.controller;

import com.astrovoluntario.dto.AuthRequestDTO;
import com.astrovoluntario.dto.AuthResponseDTO;
import com.astrovoluntario.dto.UserRequestDTO;
import com.astrovoluntario.dto.UserResponseDTO;
import com.astrovoluntario.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@Tag(name = "Autenticação", description = "Endpoints de registro e login")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;

    @PostMapping("/register")
    @Operation(summary = "Registrar novo usuário", description = "Cria uma nova conta com nome, email e senha")
    public ResponseEntity<UserResponseDTO> register(@Valid @RequestBody UserRequestDTO userRequest) {
        UserResponseDTO newUser = userService.register(userRequest);
        return ResponseEntity.ok(newUser);
    }

    @PostMapping("/login")
    @Operation(summary = "Login de usuário", description = "Autentica e retorna um token JWT. "
            + "Muitas tentativas seguidas respondem 429, com o tempo de espera em Retry-After")
    public ResponseEntity<AuthResponseDTO> login(@Valid @RequestBody AuthRequestDTO authRequest,
                                                 HttpServletRequest request) {
        AuthResponseDTO response = userService.login(authRequest, request.getRemoteAddr());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Sair de todas as sessões",
            description = "Encerra TODAS as sessões da conta, em todos os aparelhos: nenhum token emitido antes vale mais")
    public void logout(Authentication conta) {
        userService.logout(conta.getName());
    }
}
