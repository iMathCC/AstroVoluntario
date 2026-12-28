package com.astrovoluntario.service;

import com.astrovoluntario.AstroVoluntarioApplication;
import com.astrovoluntario.integration.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(OutputCaptureExtension.class)
class AdminInicialTest extends IntegrationTest {

    @Autowired
    private AdminInicial adminInicial;

    @Test
    void criaUmaVezENaoTrocaASenha(CapturedOutput log) throws Exception {
        adminInicial.garantir("Chefe@teste.com", SENHA);
        List<Map<String, Object>> depoisDaPrimeira = contas();

        adminInicial.garantir("chefe@teste.com", "outra-senha-123");
        adminInicial.garantir("outro@teste.com", "outra-senha-123");

        assertThat(contas()).isEqualTo(depoisDaPrimeira).hasSize(1);
        login("chefe@teste.com", SENHA).andExpect(status().isOk());
        get("/users", tokenDe("chefe@teste.com")).andExpect(status().isOk());
        assertThat(log.getAll()).contains("Primeiro ADMIN criado").doesNotContain("chefe@teste.com", SENHA);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
            "chefe@teste.com, null, ADMIN_PASSWORD",
            "chefe@teste.com, '', ADMIN_PASSWORD",
            "null, senha-secreta-1, ADMIN_EMAIL",
            "nao-e-email, senha-secreta-1, ADMIN_EMAIL",
            "chefe@teste.com, curta77, ADMIN_PASSWORD",
            "chefe@teste.com, '         ', ADMIN_PASSWORD",
            "chefe@teste.com, ééééééééééééééééééééééééééééééééééééé, ADMIN_PASSWORD"})
    void valorAusenteOuInvalidoImpedeOInicioSemMostrarOValor(String email, String senha, String variavel) {
        assertThatThrownBy(() -> adminInicial.garantir(email, senha))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(variavel)
                .satisfies(e -> {
                    if (email != null) {
                        assertThat(e.getMessage()).doesNotContain(email);
                    }
                    if (senha != null && !senha.isBlank()) {
                        assertThat(e.getMessage()).doesNotContain(senha);
                    }
                });
        assertThat(contas()).isEmpty();
    }

    @Test
    void naoPromoveContaExistente() {
        criarConta("Ana@teste.com", "VOLUNTARIO");
        List<Map<String, Object>> antes = contas();

        assertThatThrownBy(() -> adminInicial.garantir("ana@teste.com", SENHA))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("não será promovida")
                .hasMessageNotContaining("ana@teste.com");

        assertThat(contas()).isEqualTo(antes);
    }

    @Test
    void semVariaveisAvisaSoQuandoNaoHaAdmin(CapturedOutput log) {
        adminInicial.garantir("", "");
        assertThat(log.getAll()).contains("Nenhum ADMIN cadastrado", "ADMIN_EMAIL", "ADMIN_PASSWORD");

        int tamanho = log.getAll().length();
        criarConta("admin@teste.com", "ADMIN");
        adminInicial.garantir(null, null);
        assertThat(log.getAll().substring(tamanho)).doesNotContain("Nenhum ADMIN");
    }

    @Test
    void duasInstanciasJuntasCriamUmSo() throws Exception {
        ExecutorService threads = Executors.newFixedThreadPool(2);
        try {
            for (int rodada = 0; rodada < 5; rodada++) {
                limparContas();
                CyclicBarrier largada = new CyclicBarrier(2);
                List<Future<?>> inicios = new ArrayList<>();
                for (int i = 0; i < 2; i++) {
                    inicios.add(threads.submit(() -> {
                        largada.await();
                        adminInicial.garantir("chefe@teste.com", SENHA);
                        return null;
                    }));
                }
                for (Future<?> inicio : inicios) {
                    inicio.get();
                }
                assertThat(contas()).hasSize(1);
            }
        } finally {
            threads.shutdownNow();
        }
    }

    /** Aplicação iniciada de verdade: a senha com "${" não pode ser interpretada nem aparecer no erro. */
    @Test
    void aplicacaoNaoIniciaComValorInvalido(CapturedOutput log) {
        SpringApplication app = new SpringApplication(AstroVoluntarioApplication.class);

        assertThatThrownBy(() -> app.run("--server.port=0", "--JWT_SECRET_KEY=" + CHAVE_JWT,
                "--spring.datasource.url=" + POSTGRES.getJdbcUrl(), "--spring.datasource.username=" + POSTGRES.getUsername(),
                "--spring.datasource.password=" + POSTGRES.getPassword(),
                "--ADMIN_EMAIL=email-invalido", "--ADMIN_PASSWORD=segredo${nada}"))
                .hasStackTraceContaining("ADMIN_EMAIL: Email deve ser válido");

        assertThat(log.getAll()).doesNotContain("segredo${nada}", "email-invalido", "Tomcat started");
        assertThat(contas()).isEmpty();
    }

    private void limparContas() {
        jdbc.update("DELETE FROM users");
    }

    private List<Map<String, Object>> contas() {
        return jdbc.queryForList("SELECT * FROM users ORDER BY id");
    }
}
