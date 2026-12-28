package com.astrovoluntario.dto;

import java.util.List;

/**
 * O que uma ONG vê de um voluntário. Não estende nem reaproveita {@link VoluntarioResponseDTO}: um campo novo no
 * perfil só chega à ONG se for incluído aqui de propósito.
 */
public record VoluntarioResumoDTO(Long id, String nome, String cidade, String estado, String disponibilidade,
                                  List<String> causas, List<String> habilidades) {
}
