package com.astrovoluntario.exception;

import org.springframework.http.HttpStatus;

public class PerfilJaExisteException extends NegocioException {

    public PerfilJaExisteException() {
        super(HttpStatus.CONFLICT, "Usuário já possui perfil de voluntário.");
    }
}
