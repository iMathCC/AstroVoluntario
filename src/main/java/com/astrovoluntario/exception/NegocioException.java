package com.astrovoluntario.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** Erro esperado: a mensagem é escrita por nós e pode ser enviada ao cliente. */
@Getter
public abstract class NegocioException extends RuntimeException {

    private final HttpStatus status;

    protected NegocioException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }
}
