package com.astrovoluntario.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Optional;
import java.util.Set;

@Service
public class JwtService {

    private static final int TAMANHO_MINIMO_BYTES = 32;

    // Valores já publicados neste repositório (compose, .env.example e testes): qualquer um pode assinar com eles.
    private static final Set<String> CHAVES_PUBLICAS = Set.of(
            "dev-secret-key-change-me-in-production-32bytes-min",
            "troque-por-uma-chave-de-pelo-menos-32-bytes",
            "test-secret-key-with-at-least-32-bytes-for-hmac-sha256");

    private final SecretKey chave;
    private final long expirationTime;

    public JwtService(
            @Value("#{@variaveis.valorBruto('JWT_SECRET_KEY')}") String secretKey,
            @Value("${jwt.expiration:86400000}") long expirationTime
    ) {
        this.chave = criarChave(secretKey);
        this.expirationTime = expirationTime;
    }

    // As mensagens nunca incluem o valor recebido.
    private static SecretKey criarChave(String valor) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalStateException("JWT_SECRET_KEY não configurada. Gere uma com: openssl rand -base64 48");
        }
        if (CHAVES_PUBLICAS.contains(valor.trim())) {
            throw new IllegalStateException(
                    "JWT_SECRET_KEY usa um valor de exemplo público. Gere uma com: openssl rand -base64 48");
        }
        byte[] bytes = valor.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < TAMANHO_MINIMO_BYTES) {
            throw new IllegalStateException("JWT_SECRET_KEY deve ter pelo menos " + TAMANHO_MINIMO_BYTES
                    + " bytes. Gere uma com: openssl rand -base64 48");
        }
        return Keys.hmacShaKeyFor(bytes);
    }

    // Gera um token para o usuário
    public String generateToken(String username) {
        Date agora = new Date();
        return Jwts.builder()
                .subject(username)
                .issuedAt(agora)
                .expiration(new Date(agora.getTime() + expirationTime))
                .signWith(chave, Jwts.SIG.HS256)
                .compact();
    }

    /** Email do token, ou vazio se ele for malformado, vencido, sem vencimento ou com assinatura inválida. */
    public Optional<String> extrairEmailValido(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(chave).build().parseSignedClaims(token).getPayload();
            return claims.getExpiration() == null ? Optional.empty() : Optional.ofNullable(claims.getSubject());
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
