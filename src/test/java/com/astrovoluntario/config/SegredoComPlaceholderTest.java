package com.astrovoluntario.config;

import com.astrovoluntario.AstroVoluntarioApplication;
import com.astrovoluntario.integration.IntegrationTest;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/** Aplicação iniciada de verdade: segredos com "${" são usados como estão e nunca aparecem no log. */
@ExtendWith(OutputCaptureExtension.class)
class SegredoComPlaceholderTest extends IntegrationTest {

    private static final String CHAVE = "segredo-da-chave-${nada}-com-mais-de-32-bytes";
    private static final String SENHA_BANCO = "segredo-do-banco-${nada}";

    @Test
    void iniciaUsandoOsValoresComoEstao(CapturedOutput log) {
        jdbc.execute("DROP ROLE IF EXISTS com_placeholder");
        jdbc.execute("CREATE ROLE com_placeholder SUPERUSER LOGIN PASSWORD '" + SENHA_BANCO + "'");

        try (ConfigurableApplicationContext app = iniciar("com_placeholder", SENHA_BANCO, CHAVE)) {
            assertThat(app.getBean(JdbcTemplate.class).queryForObject("SELECT current_user", String.class))
                    .isEqualTo("com_placeholder");
            String token = app.getBean(JwtService.class).generateToken("ana@teste.com", 0);
            assertThat(Jwts.parser().verifyWith(Keys.hmacShaKeyFor(CHAVE.getBytes(StandardCharsets.UTF_8))).build()
                    .parseSignedClaims(token).getPayload().getSubject()).isEqualTo("ana@teste.com");
        }
        assertThat(log.getAll()).doesNotContain("segredo-");
    }

    @ParameterizedTest
    @CsvSource({
            "segredo-do-banco-${nada}, segredo-da-chave-${nada}-com-mais-de-32-bytes, password authentication failed",
            "segredo-do-banco-${nada:x}, segredo-da-chave-${nada}-com-mais-de-32-bytes, password authentication failed",
            "'', segredo-${nada}, JWT_SECRET_KEY deve ter pelo menos"})
    void falhaDeInicioNaoMostraOsValores(String senhaBanco, String chave, String motivo, CapturedOutput log) {
        String senha = senhaBanco.isEmpty() ? POSTGRES.getPassword() : senhaBanco;

        Throwable erro = catchThrowable(() -> iniciar(POSTGRES.getUsername(), senha, chave).close());

        assertThat(erro).hasStackTraceContaining(motivo);
        assertThat(log.getAll()).contains(motivo).doesNotContain("segredo-", "Tomcat started");
    }

    private ConfigurableApplicationContext iniciar(String usuario, String senhaBanco, String chave) {
        return new SpringApplication(AstroVoluntarioApplication.class).run("--server.port=0",
                "--spring.datasource.url=" + POSTGRES.getJdbcUrl(), "--spring.datasource.username=" + usuario,
                "--DB_PASSWORD=" + senhaBanco, "--JWT_SECRET_KEY=" + chave, "--ADMIN_EMAIL=", "--ADMIN_PASSWORD=");
    }
}
