package com.astrovoluntario.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.Map;

/** Corpo único de todos os erros da API. {@code errors} só aparece em erro de validação. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErroResposta(LocalDateTime timestamp, int status, String error, String message,
                           Map<String, String> errors) {

    public static ErroResposta de(HttpStatus status, String error, String message) {
        return new ErroResposta(LocalDateTime.now(), status.value(), error, message, null);
    }

    public static ErroResposta validacao(Map<String, String> errors) {
        return new ErroResposta(LocalDateTime.now(), HttpStatus.BAD_REQUEST.value(), "Erro de validação",
                "Um ou mais campos são inválidos.", errors);
    }

    public static ErroResposta naoAutenticado() {
        return de(HttpStatus.UNAUTHORIZED, "Não autenticado", "Token ausente, inválido ou expirado.");
    }

    public static ErroResposta acessoNegado() {
        return de(HttpStatus.FORBIDDEN, "Acesso negado!", "Você não tem permissão para acessar este recurso.");
    }
}
