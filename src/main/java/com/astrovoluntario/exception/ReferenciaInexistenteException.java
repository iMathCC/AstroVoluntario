package com.astrovoluntario.exception;

import org.springframework.http.HttpStatus;

public class ReferenciaInexistenteException extends NegocioException {

    public ReferenciaInexistenteException(String detalhe) {
        super(HttpStatus.BAD_REQUEST, "Ids inexistentes: " + detalhe);
    }
}
