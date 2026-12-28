package com.astrovoluntario.exception;

import org.springframework.http.HttpStatus;

public class PerfilNaoEncontradoException extends NegocioException {

    public PerfilNaoEncontradoException() {
        super(HttpStatus.NOT_FOUND, "Perfil de voluntário não encontrado.");
    }
}
