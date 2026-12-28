package com.astrovoluntario.controller;

import com.astrovoluntario.dto.PaginaDTO;
import com.astrovoluntario.dto.VoluntarioRequestDTO;
import com.astrovoluntario.dto.VoluntarioResponseDTO;
import com.astrovoluntario.service.VoluntarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/voluntarios")
@RequiredArgsConstructor
@Tag(name = "Voluntários", description = "Endpoints para gestão de perfis de voluntários")
public class VoluntarioController {

    private final VoluntarioService voluntarioService;

    @PostMapping("/me/perfil")
    @PreAuthorize("hasRole('VOLUNTARIO')")
    @Operation(summary = "Criar perfil de voluntário", description = "Cria o perfil completo do voluntário para o usuário logado")
    public ResponseEntity<VoluntarioResponseDTO> criarPerfil(@Valid @RequestBody VoluntarioRequestDTO request) {
        VoluntarioResponseDTO response = voluntarioService.criarPerfil(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('VOLUNTARIO')")
    @Operation(summary = "Meu perfil", description = "Retorna o perfil do voluntário logado")
    public ResponseEntity<VoluntarioResponseDTO> meuPerfil() {
        VoluntarioResponseDTO response = voluntarioService.meuPerfil();
        return ResponseEntity.ok(response);
    }

    @PutMapping("/me/perfil")
    @PreAuthorize("hasRole('VOLUNTARIO')")
    @Operation(summary = "Substituir meu perfil", description = "Substitui todos os dados do perfil; campo ausente fica vazio. Não altera a conta")
    public ResponseEntity<VoluntarioResponseDTO> substituirPerfil(@Valid @RequestBody VoluntarioRequestDTO request) {
        return ResponseEntity.ok(voluntarioService.substituirPerfil(request));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'ONG')")
    @Operation(summary = "Listar voluntários", description = "Paginado. ADMIN recebe o perfil completo; ONG não recebe dados pessoais")
    public ResponseEntity<PaginaDTO<?>> listar(
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "Página começa em 0")
            @Max(value = 20_000_000, message = "Página deve ser no máximo 20000000") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "Tamanho deve ser no mínimo 1")
            @Max(value = 100, message = "Tamanho deve ser no máximo 100") int size) {
        return ResponseEntity.ok(voluntarioService.listar(page, size));
    }
}
