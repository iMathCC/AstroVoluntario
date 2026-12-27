package com.astrovoluntario.dto;

import com.astrovoluntario.validation.MaxBytes;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UserRequestDTO {
    @NotBlank(message = "Nome é obrigatório!")
    @Size(min = 2, max = 100, message = "Nome deve ter entre 2 e 100 caracteres")
    private String nome;

    @NotBlank(message = "Email é obrigatório!")
    @Email(message = "Email deve ser válido")
    @Size(max = 255, message = "Email deve ter no máximo 255 caracteres")
    private String email;

    @NotBlank(message = "Senha é obrigatória!")
    @Size(min = 8, message = "Senha deve ter no mínimo 8 caracteres")
    // O BCrypt só considera os primeiros 72 bytes
    @MaxBytes(value = 72, message = "Senha deve ter no máximo 72 bytes")
    private String senha;
}
