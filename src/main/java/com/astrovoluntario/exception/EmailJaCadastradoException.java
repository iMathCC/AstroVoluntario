package com.astrovoluntario.exception;

import org.springframework.http.HttpStatus;

public class EmailJaCadastradoException extends NegocioException {

    public EmailJaCadastradoException() {
        super(HttpStatus.CONFLICT, "Email já cadastrado!");
    }
}
