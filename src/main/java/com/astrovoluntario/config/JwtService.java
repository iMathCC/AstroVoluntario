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
    private static final String VERSAO = "ver";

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

    /** Conta e versão que o token afirma ter. */
    public record Dados(String email, int versao) {
    }

    public String generateToken(String username, int versao) {
        Date agora = new Date();
        return Jwts.builder()
                .subject(username)
                .claim(VERSAO, versao)
                .issuedAt(agora)
                .expiration(new Date(agora.getTime() + expirationTime))
                .signWith(chave, Jwts.SIG.HS256)
                .compact();
    }

    /** Vazio se o token for malformado, vencido, sem vencimento, sem conta, sem versão ou com assinatura inválida. */
    public Optional<Dados> extrairDadosValidos(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(chave).build().parseSignedClaims(token).getPayload();
            Integer versao = claims.get(VERSAO, Integer.class);
            return claims.getExpiration() == null || claims.getSubject() == null || versao == null
                    ? Optional.empty() : Optional.of(new Dados(claims.getSubject(), versao));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
