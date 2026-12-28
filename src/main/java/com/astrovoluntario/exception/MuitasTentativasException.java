package com.astrovoluntario.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class MuitasTentativasException extends NegocioException {

    private final long segundosParaTentar;

    public MuitasTentativasException(long segundosParaTentar) {
        super(HttpStatus.TOO_MANY_REQUESTS, "Muitas tentativas de login. Tente novamente mais tarde.");
        this.segundosParaTentar = segundosParaTentar;
    }
}
