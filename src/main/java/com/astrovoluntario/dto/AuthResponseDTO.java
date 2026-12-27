package com.astrovoluntario.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponseDTO {
    @ToString.Exclude
    private String token;
    @ToString.Exclude
    private String email;
    private String nome;
}