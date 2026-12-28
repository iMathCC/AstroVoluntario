package com.astrovoluntario.controller;

import com.astrovoluntario.dto.PaginaDTO;
import com.astrovoluntario.dto.UserRequestDTO;
import com.astrovoluntario.dto.UserResponseDTO;
import com.astrovoluntario.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/users")
@Tag(name = "Usuários", description = "Endpoints de gerenciamento de usuários")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService){
        this.userService = userService;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Listar todos os usuários", description = "Paginado, em ordem de cadastro")
    public ResponseEntity<PaginaDTO<UserResponseDTO>> listarUsuarios(
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "Página começa em 0")
            @Max(value = 20_000_000, message = "Página deve ser no máximo 20000000") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "Tamanho deve ser no mínimo 1")
            @Max(value = 100, message = "Tamanho deve ser no máximo 100") int size) {
        return ResponseEntity.ok(userService.listar(page, size));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Criar novo usuário", description = "Cadastra um novo usuário no sistema")
    public ResponseEntity<UserResponseDTO> criarUsuario(@Valid @RequestBody UserRequestDTO request){
        UserResponseDTO response = userService.register(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @PostMapping("/register/admin")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Registrar ADMIN", description = "Apenas ADMIN pode criar outro ADMIN")
    public ResponseEntity<UserResponseDTO> registerAdmin(@Valid @RequestBody UserRequestDTO userRequest) {
        UserResponseDTO newUser = userService.registerAdmin(userRequest);
        return ResponseEntity.ok(newUser);
    }

    @PostMapping("/register/ong")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Registrar ONG", description = "Apenas ADMIN pode criar contas de ONG")
    public ResponseEntity<UserResponseDTO> registerOng(@Valid @RequestBody UserRequestDTO userRequest) {
        return ResponseEntity.ok(userService.registerOng(userRequest));
    }
}
