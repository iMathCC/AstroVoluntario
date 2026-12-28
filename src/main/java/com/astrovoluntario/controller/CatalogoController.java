package com.astrovoluntario.controller;

import com.astrovoluntario.dto.ItemCatalogoDTO;
import com.astrovoluntario.repository.CausaRepository;
import com.astrovoluntario.repository.HabilidadeRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "Catálogo", description = "Causas e habilidades disponíveis para o perfil")
public class CatalogoController {

    // O nome é único no banco, então a ordem é sempre a mesma
    private static final Sort POR_NOME = Sort.by("nome");

    private final CausaRepository causaRepository;
    private final HabilidadeRepository habilidadeRepository;

    @GetMapping("/causas")
    @Operation(summary = "Listar causas", description = "Para qualquer conta autenticada")
    public List<ItemCatalogoDTO> causas() {
        return causaRepository.findAll(POR_NOME).stream()
                .map(c -> new ItemCatalogoDTO(c.getId(), c.getNome())).toList();
    }

    @GetMapping("/habilidades")
    @Operation(summary = "Listar habilidades", description = "Para qualquer conta autenticada")
    public List<ItemCatalogoDTO> habilidades() {
        return habilidadeRepository.findAll(POR_NOME).stream()
                .map(h -> new ItemCatalogoDTO(h.getId(), h.getNome())).toList();
    }
}
