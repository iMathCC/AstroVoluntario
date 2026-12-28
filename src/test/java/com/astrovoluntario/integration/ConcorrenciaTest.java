package com.astrovoluntario.integration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Corrida real: uma trava na tabela deixa as duas requisições passarem pela checagem "já existe?"
 * e só as solta quando ambas estão paradas no INSERT.
 */
@ExtendWith(OutputCaptureExtension.class)
class ConcorrenciaTest extends IntegrationTest {

    @Autowired
    private DataSource dataSource;

    @Test
    void doisCadastrosSimultaneosComOMesmoEmail(CapturedOutput log) throws Exception {
        List<MockHttpServletResponse> respostas = emCorrida("users",
                () -> registrar("Ana@teste.com", SENHA).andReturn().getResponse(),
                () -> registrar("ana@teste.com", SENHA).andReturn().getResponse());

        verificar(respostas, HttpStatus.OK);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users", Long.class)).isEqualTo(1);
        // O PostgreSQL informa o valor duplicado no detalhe do erro; ele não pode ir para o log.
        assertThat(log.getAll()).doesNotContainIgnoringCase("ana@teste.com");
    }

    @Test
    void doisPerfisSimultaneosDoMesmoUsuario() throws Exception {
        criarConta("ana@teste.com", "VOLUNTARIO");
        String token = tokenDe("ana@teste.com");
        Callable<MockHttpServletResponse> criar = () -> post("/voluntarios/me/perfil", token, Map.of(
                "nome", "Conta Teste", "email", "ana@teste.com", "senha", SENHA, "cidade", "Patos"))
                .andReturn().getResponse();

        verificar(emCorrida("voluntarios", criar, criar), HttpStatus.CREATED);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM voluntarios", Long.class)).isEqualTo(1);
    }

    @Test
    void duasAlteracoesSimultaneasDoMesmoPerfil() throws Exception {
        criarConta("ana@teste.com", "VOLUNTARIO");
        String token = tokenDe("ana@teste.com");
        post("/voluntarios/me/perfil", token, Map.of("habilidades", List.of(3))).andReturn();
        ExecutorService threads = Executors.newFixedThreadPool(2);
        try {
            for (int rodada = 0; rodada < 20; rodada++) {
                CyclicBarrier largada = new CyclicBarrier(2);
                Callable<Integer> alterar = () -> {
                    largada.await();
                    return chamar(HttpMethod.PUT, "/voluntarios/me/perfil", token, Map.of("habilidades", List.of(1, 2)))
                            .andReturn().getResponse().getStatus();
                };
                assertThat(List.of(threads.submit(alterar), threads.submit(alterar)))
                        .allSatisfy(f -> assertThat(f.get(20, TimeUnit.SECONDS)).isEqualTo(200));
            }
        } finally {
            threads.shutdownNow();
        }
    }

    private void verificar(List<MockHttpServletResponse> respostas, HttpStatus sucesso) throws Exception {
        assertThat(respostas).extracting(MockHttpServletResponse::getStatus)
                .containsExactlyInAnyOrder(sucesso.value(), 409);
        for (MockHttpServletResponse r : respostas) {
            assertThat(r.getContentAsString()).doesNotContain("constraint").doesNotContain("insert into");
        }
    }

    private List<MockHttpServletResponse> emCorrida(String tabela, Callable<MockHttpServletResponse> a,
                                                    Callable<MockHttpServletResponse> b) throws Exception {
        ExecutorService threads = Executors.newFixedThreadPool(2);
        try (Connection trava = dataSource.getConnection(); Statement sql = trava.createStatement()) {
            trava.setAutoCommit(false);
            sql.execute("LOCK TABLE " + tabela + " IN SHARE MODE"); // permite SELECT, segura INSERT
            Future<MockHttpServletResponse> f1 = threads.submit(a);
            Future<MockHttpServletResponse> f2 = threads.submit(b);
            esperarDoisInsertsParados(tabela);
            trava.rollback();
            return List.of(f1.get(20, TimeUnit.SECONDS), f2.get(20, TimeUnit.SECONDS));
        } finally {
            threads.shutdownNow();
        }
    }

    private void esperarDoisInsertsParados(String tabela) throws InterruptedException {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (jdbc.queryForObject("SELECT count(*) FROM pg_locks WHERE NOT granted AND relation = ?::regclass",
                Long.class, tabela) < 2) {
            assertThat(System.nanoTime()).as("as duas requisições deveriam chegar ao INSERT").isLessThan(limite);
            Thread.sleep(20);
        }
    }
}
