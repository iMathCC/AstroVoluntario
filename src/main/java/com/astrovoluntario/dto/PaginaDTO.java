package com.astrovoluntario.dto;

import org.springframework.data.domain.Page;

import java.util.List;

/** {@code pagina} começa em 0; {@code total} é a quantidade de itens em todas as páginas. */
public record PaginaDTO<T>(List<T> itens, int pagina, int tamanho, long total) {

    public static <T> PaginaDTO<T> de(Page<T> page) {
        return new PaginaDTO<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements());
    }
}
