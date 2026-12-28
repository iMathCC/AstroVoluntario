package com.astrovoluntario.integration;

import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpHeaders;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TokenInvalidoTest extends IntegrationTest {

    private static final String EMAIL = "ana@teste.com";
    private static final SecretKey CHAVE = Keys.hmacShaKeyFor(CHAVE_JWT.getBytes(StandardCharsets.UTF_8));

    enum Token {
        VAZIO, MALFORMADO, VENCIDO, ASSINATURA_ERRADA, SEM_ASSINATURA, SEM_VENCIMENTO, SEM_USUARIO, USUARIO_REMOVIDO,
        SEM_VERSAO, VERSAO_ANTIGA, VERSAO_FUTURA, VERSAO_EM_TEXTO;

        String gerar() {
            Date futuro = new Date(System.currentTimeMillis() + 60_000);
            return switch (this) {
                case VAZIO -> "";
                case MALFORMADO -> "isto-nao-e-um-jwt";
                case VENCIDO -> comVersao(1).subject(EMAIL)
                        .expiration(new Date(System.currentTimeMillis() - 60_000)).signWith(CHAVE).compact();
                case ASSINATURA_ERRADA -> comVersao(1).subject(EMAIL).expiration(futuro)
                        .signWith(Jwts.SIG.HS256.key().build()).compact();
                case SEM_ASSINATURA -> comVersao(1).subject(EMAIL).expiration(futuro).compact();
                case SEM_VENCIMENTO -> comVersao(1).subject(EMAIL).signWith(CHAVE).compact();
                case SEM_USUARIO -> comVersao(1).expiration(futuro).signWith(CHAVE).compact();
                case USUARIO_REMOVIDO -> comVersao(1).subject("removida@teste.com").expiration(futuro)
                        .signWith(CHAVE).compact();
                case SEM_VERSAO -> Jwts.builder().subject(EMAIL).expiration(futuro).signWith(CHAVE).compact();
                case VERSAO_ANTIGA -> comVersao(0).subject(EMAIL).expiration(futuro).signWith(CHAVE).compact();
                case VERSAO_FUTURA -> comVersao(2).subject(EMAIL).expiration(futuro).signWith(CHAVE).compact();
                case VERSAO_EM_TEXTO -> comVersao("1").subject(EMAIL).expiration(futuro).signWith(CHAVE).compact();
            };
        }
    }

    private static JwtBuilder comVersao(Object versao) {
        return Jwts.builder().claim("ver", versao);
    }

    @BeforeEach
    void conta() {
        criarConta(EMAIL, "ADMIN");
        jdbc.update("UPDATE users SET versao_token = 1");
    }

    /** Sem este, os casos abaixo poderiam ser recusados por outro motivo. */
    @Test
    void tokenComAVersaoDaContaVale() throws Exception {
        String token = comVersao(1).subject(EMAIL).expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(CHAVE).compact();

        get("/users", token).andExpect(status().isOk());
    }

    @ParameterizedTest
    @EnumSource(Token.class)
    void rotaProtegidaResponde401EmJson(Token token) throws Exception {
        get("/users", token.gerar())
                .andExpect(erro(401))
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
    }

    @ParameterizedTest
    @EnumSource(Token.class)
    void rotaPublicaContinuaFuncionando(Token token) throws Exception {
        post("/auth/login", token.gerar(), Map.of("email", EMAIL, "senha", SENHA)).andExpect(status().isOk());
        get("/api-docs", token.gerar()).andExpect(status().isOk());
    }
}
