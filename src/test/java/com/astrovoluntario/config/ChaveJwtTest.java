package com.astrovoluntario.config;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChaveJwtTest {

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {
            "", "                                        ",
            "chave-curta-com-31-bytes-abcdef",
            // valores que já foram publicados neste repositório
            "dev-secret-key-change-me-in-production-32bytes-min",
            "troque-por-uma-chave-de-pelo-menos-32-bytes",
            "test-secret-key-with-at-least-32-bytes-for-hmac-sha256",
            " troque-por-uma-chave-de-pelo-menos-32-bytes "})
    void recusaChaveAusenteCurtaOuPublicaSemMostrarOValor(String chave) {
        assertThatThrownBy(() -> new JwtService(chave, 1000))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET_KEY")
                .satisfies(e -> {
                    if (chave != null && !chave.isBlank()) {
                        assertThat(e.getMessage()).doesNotContain(chave.trim());
                    }
                });
    }

    /** 16 caracteres, 32 bytes em UTF-8. Falha se a leitura usar o charset padrão da JVM e ele não for UTF-8. */
    @Test
    void leAChaveComoUtf8() {
        String chave = "éàüõçñéàüõçñéàüõ";
        String token = new JwtService(chave, 60_000).generateToken("ana@teste.com", 0);

        assertThat(Jwts.parser().verifyWith(Keys.hmacShaKeyFor(chave.getBytes(StandardCharsets.UTF_8))).build()
                .parseSignedClaims(token).getPayload().getSubject()).isEqualTo("ana@teste.com");
    }

    @Test
    void composeNaoTemChavePadrao() throws Exception {
        assertThat(Files.readString(Path.of("docker-compose.yml")))
                .contains("${JWT_SECRET_KEY")
                .doesNotContain("JWT_SECRET_KEY:-", "dev-secret-key");
    }
}
