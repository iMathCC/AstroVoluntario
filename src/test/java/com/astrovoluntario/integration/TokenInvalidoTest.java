package com.astrovoluntario.integration;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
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
        VAZIO, MALFORMADO, VENCIDO, ASSINATURA_ERRADA, SEM_ASSINATURA, SEM_VENCIMENTO, SEM_USUARIO, USUARIO_REMOVIDO;

        String gerar() {
            Date futuro = new Date(System.currentTimeMillis() + 60_000);
            return switch (this) {
                case VAZIO -> "";
                case MALFORMADO -> "isto-nao-e-um-jwt";
                case VENCIDO -> Jwts.builder().subject(EMAIL)
                        .expiration(new Date(System.currentTimeMillis() - 60_000)).signWith(CHAVE).compact();
                case ASSINATURA_ERRADA -> Jwts.builder().subject(EMAIL).expiration(futuro)
                        .signWith(Jwts.SIG.HS256.key().build()).compact();
                case SEM_ASSINATURA -> Jwts.builder().subject(EMAIL).expiration(futuro).compact();
                case SEM_VENCIMENTO -> Jwts.builder().subject(EMAIL).signWith(CHAVE).compact();
                case SEM_USUARIO -> Jwts.builder().expiration(futuro).signWith(CHAVE).compact();
                case USUARIO_REMOVIDO -> Jwts.builder().subject("removida@teste.com").expiration(futuro)
                        .signWith(CHAVE).compact();
            };
        }
    }

    @BeforeEach
    void conta() {
        criarConta(EMAIL, "ADMIN");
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
