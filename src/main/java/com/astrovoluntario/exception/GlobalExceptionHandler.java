package com.astrovoluntario.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(NegocioException.class)
    public ResponseEntity<Object> handleNegocio(NegocioException ex) {
        return responder(ErroResposta.de(ex.getStatus(), "Erro na requisição", ex.getMessage()));
    }

    @ExceptionHandler(MuitasTentativasException.class)
    public ResponseEntity<Object> handleMuitasTentativas(MuitasTentativasException ex) {
        return ResponseEntity.status(ex.getStatus())
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getSegundosParaTentar()))
                .body(ErroResposta.de(ex.getStatus(), "Erro na requisição", ex.getMessage()));
    }

    // Mesma mensagem para email inexistente e senha errada
    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<Object> handleLogin(BadCredentialsException ex) {
        return responder(ErroResposta.de(HttpStatus.UNAUTHORIZED, "Não autenticado", "Email ou senha inválidos."));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Object> handleAutenticacao(AuthenticationException ex) {
        // Falha interna durante o login (ex.: banco fora do ar) não é credencial errada
        return ex instanceof InternalAuthenticationServiceException
                ? handleInesperado(ex) : responder(ErroResposta.naoAutenticado());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Object> handleAcessoNegado(AccessDeniedException ex) {
        return responder(ErroResposta.acessoNegado());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Object> handleIntegridade(DataIntegrityViolationException ex) {
        return ErroDeBanco.valorInvalido(ex)
                ? responder(ErroResposta.de(HttpStatus.BAD_REQUEST, "Erro na requisição", "Requisição inválida."))
                : handleInesperado(ex);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleInesperado(Exception ex) {
        log.error("Erro inesperado", ex);
        return responder(ErroResposta.de(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno no servidor!",
                "Ocorreu um erro inesperado. Tente novamente mais tarde."));
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(erro -> errors.put(erro.getField(), erro.getDefaultMessage()));
        return responder(ErroResposta.validacao(errors));
    }

    // Parâmetros da URL, como page e size
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new HashMap<>();
        ex.getParameterValidationResults().forEach(resultado -> resultado.getResolvableErrors().forEach(erro ->
                errors.put(resultado.getMethodParameter().getParameterName(), erro.getDefaultMessage())));
        return responder(ErroResposta.validacao(errors));
    }

    // Demais erros do Spring MVC: JSON malformado (400), rota inexistente (404), método (405), content-type (415)...
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        if (statusCode.is5xxServerError()) {
            return handleInesperado(ex);
        }
        HttpStatus status = HttpStatus.valueOf(statusCode.value());
        String mensagem = switch (status) {
            case BAD_REQUEST -> "Requisição inválida.";
            case NOT_FOUND -> "Recurso não encontrado.";
            case METHOD_NOT_ALLOWED -> "Método não permitido para este recurso.";
            case UNSUPPORTED_MEDIA_TYPE -> "Tipo de conteúdo não suportado.";
            default -> "Não foi possível processar a requisição.";
        };
        return ResponseEntity.status(status).headers(headers)
                .body(ErroResposta.de(status, "Erro na requisição", mensagem));
    }

    private static ResponseEntity<Object> responder(ErroResposta corpo) {
        return ResponseEntity.status(corpo.status()).body(corpo);
    }
}
