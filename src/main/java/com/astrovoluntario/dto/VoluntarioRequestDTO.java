package com.astrovoluntario.dto;

import com.astrovoluntario.validation.CoordenadasValidas;
import jakarta.validation.constraints.*;
import lombok.*;

import java.time.LocalDate;
import java.util.List;

/** Só dados do voluntário. Campos da conta (nome, email, senha) enviados por clientes antigos são ignorados. */
@CoordenadasValidas
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VoluntarioRequestDTO {

    @Past(message = "Data de nascimento deve ser no passado")
    private LocalDate dataNascimento;

    @Pattern(regexp = "\\(?\\d{2}\\)?\\s?\\d{4,5}-?\\d{4}", message = "Telefone inválido")
    private String telefone;

    @Size(max = 100, message = "Cidade deve ter no máximo 100 caracteres")
    private String cidade;

    @Pattern(regexp = "[A-Z]{2}", message = "Estado deve ter 2 letras maiúsculas")
    private String estado;

    private Double latitude;
    private Double longitude;

    @Size(max = 20, message = "Disponibilidade deve ter no máximo 20 caracteres")
    private String disponibilidade;

    private List<@NotNull(message = "Id não pode ser nulo") Long> habilidades;
    private List<@NotNull(message = "Id não pode ser nulo") Long> causas;
}