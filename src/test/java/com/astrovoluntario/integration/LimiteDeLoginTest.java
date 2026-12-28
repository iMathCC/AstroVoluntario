package com.astrovoluntario.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Limites padrão: 5 tentativas por e-mail + IP e 30 por IP, a cada 15 minutos. */
class LimiteDeLoginTest extends IntegrationTest {

    private static final String ANA = "ana@teste.com";
    private static final String IP = "203.0.113.10";
    private static final String OUTRO_IP = "203.0.113.20";
    private static final int POR_PAR = 5;
    private static final int POR_IP = 30;

    @BeforeEach
    void conta() {
        criarConta(ANA, "VOLUNTARIO");
    }

    @Test
    void vinteLoginsErradosSimultaneosNaoPassamDoLimite() throws Exception {
        List<Integer> respostas = simultaneos(20, i -> ANA);

        assertThat(respostas).containsOnly(401, 429);
        assertThat(respostas).filteredOn(s -> s == 401).hasSize(POR_PAR);
    }

    @Test
    void emailsDiferentesSimultaneosNaoPassamDoLimiteDoIp() throws Exception {
        List<Integer> respostas = simultaneos(POR_IP + 10, i -> "conta" + i + "@teste.com");

        assertThat(respostas).containsOnly(401, 429);
        assertThat(respostas).filteredOn(s -> s == 401).hasSize(POR_IP);
    }

    @Test
    void excederResponde429ComRetryAfterMesmoComASenhaCerta() throws Exception {
        errar(ANA, IP, POR_PAR);

        MockHttpServletResponse resposta = tentar(ANA, SENHA, IP).andExpect(erro(429)).andReturn().getResponse();

        assertThat(Integer.parseInt(resposta.getHeader(HttpHeaders.RETRY_AFTER))).isBetween(1, 15 * 60);
    }

    @Test
    void maiusculasNoEmailNaoDaoMaisTentativas() throws Exception {
        errar(ANA, IP, POR_PAR);

        tentar("ANA@teste.com", "senha-errada", IP).andExpect(erro(429));
    }

    /** Para o banco, lower('\u0130') é "i"; para o Java, é "i" seguido de um ponto combinante. */
    @Test
    void variacaoComIMaiusculoComPontoNaoDaMaisTentativas() throws Exception {
        criarConta("ivo@teste.com", "VOLUNTARIO");
        errar("ivo@teste.com", IP, POR_PAR);
        tentar("ivo@teste.com", SENHA, IP).andExpect(erro(429));

        int resposta = tentar("\u0130vo@teste.com", SENHA, IP).andReturn().getResponse().getStatus();

        assertThat(resposta).isIn(401, 429);
    }

    @Test
    void contaAntigaComMaiusculasEntraEUsaUmSoContador() throws Exception {
        criarConta("Rui@Teste.com", "VOLUNTARIO");
        tentar("Rui@Teste.com", SENHA, IP).andExpect(status().isOk());
        tentar("rui@teste.com", SENHA, IP).andExpect(status().isOk());

        errar("Rui@Teste.com", IP, POR_PAR);

        tentar("rui@teste.com", SENHA, IP).andExpect(erro(429));
    }

    @Test
    void outroEmailEOutroIpNaoSaoBloqueadosPeloContadorDoPar() throws Exception {
        criarConta("bia@teste.com", "VOLUNTARIO");
        errar(ANA, IP, POR_PAR);

        tentar(ANA, SENHA, IP).andExpect(erro(429));
        tentar("bia@teste.com", SENHA, IP).andExpect(status().isOk());
        tentar(ANA, SENHA, OUTRO_IP).andExpect(status().isOk());
    }

    @Test
    void limitePorIpBloqueiaQualquerEmailDaqueleIp() throws Exception {
        for (int i = 0; i < POR_IP; i++) {
            tentar("conta" + i + "@teste.com", "senha-errada", IP).andExpect(erro(401));
        }

        tentar(ANA, SENHA, IP).andExpect(erro(429));
        tentar(ANA, SENHA, OUTRO_IP).andExpect(status().isOk());
    }

    @Test
    void tentativaRecusadaNaoGastaOLimiteDoIp() throws Exception {
        criarConta("bia@teste.com", "VOLUNTARIO");
        errar(ANA, IP, POR_PAR);
        for (int i = 0; i < POR_IP; i++) {
            tentar(ANA, "senha-errada", IP).andExpect(erro(429));
        }

        tentar("bia@teste.com", SENHA, IP).andExpect(status().isOk());
    }

    @Test
    void depoisDaJanelaPodeTentarDeNovo() throws Exception {
        errar(ANA, IP, POR_PAR);
        tentar(ANA, SENHA, IP).andExpect(erro(429));

        vencerJanela();

        errar(ANA, IP, POR_PAR);
        tentar(ANA, SENHA, IP).andExpect(erro(429));
    }

    @Test
    void loginCorretoZeraOContadorDoParMasNaoODoIp() throws Exception {
        for (int i = 0; i < POR_IP / POR_PAR; i++) {
            errar(ANA, IP, POR_PAR - 1);
            tentar(ANA, SENHA, IP).andExpect(status().isOk());
        }

        tentar(ANA, SENHA, IP).andExpect(erro(429));
        tentar(ANA, SENHA, OUTRO_IP).andExpect(status().isOk());
    }

    @Test
    void respostaNaoRevelaSeAContaExiste() throws Exception {
        for (int i = 0; i < POR_PAR; i++) {
            assertThat(corpo(tentar(ANA, "senha-errada", IP).andExpect(erro(401))))
                    .isEqualTo(corpo(tentar("ninguem@teste.com", "senha-errada", IP).andExpect(erro(401))));
        }
        ResultActions existe = tentar(ANA, "senha-errada", IP).andExpect(erro(429));
        ResultActions naoExiste = tentar("ninguem@teste.com", "senha-errada", IP).andExpect(erro(429));

        assertThat(corpo(existe)).isEqualTo(corpo(naoExiste));
        assertThat(existe.andReturn().getResponse().getHeaderNames())
                .isEqualTo(naoExiste.andReturn().getResponse().getHeaderNames());
    }

    @Test
    void cabecalhoXForwardedForNaoMudaOIp() throws Exception {
        for (int i = 0; i < POR_PAR; i++) {
            mvc.perform(requisicao(ANA, "senha-errada", IP).header("X-Forwarded-For", "198.51.100." + i))
                    .andExpect(erro(401));
        }

        mvc.perform(requisicao(ANA, SENHA, IP).header("X-Forwarded-For", "198.51.100.99")).andExpect(erro(429));
    }

    @Test
    void tabelaNaoGuardaEmailNemIpESoMantemRegistrosNaJanela() throws Exception {
        errar(ANA, IP, 2);
        assertThat(jdbc.queryForList("SELECT t::text FROM tentativas_login t", String.class))
                .hasSize(2).noneMatch(linha -> linha.contains("ana") || linha.contains(IP));

        vencerJanela();
        tentar("ninguem@teste.com", "senha-errada", OUTRO_IP).andExpect(erro(401));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM tentativas_login", Long.class)).isEqualTo(2);
    }

    private void vencerJanela() {
        jdbc.update("UPDATE tentativas_login SET expira_em = now() - interval '1 second'");
    }

    private void errar(String email, String ip, int vezes) throws Exception {
        for (int i = 0; i < vezes; i++) {
            tentar(email, "senha-errada", ip).andExpect(erro(401));
        }
    }

    private ResultActions tentar(String email, String senha, String ip) throws Exception {
        return mvc.perform(requisicao(email, senha, ip));
    }

    private MockHttpServletRequestBuilder requisicao(
            String email, String senha, String ip) {
        return MockMvcRequestBuilders.post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email, "senha", senha)))
                .with(req -> {
                    req.setRemoteAddr(ip);
                    return req;
                });
    }

    private String corpo(ResultActions resposta) throws Exception {
        ObjectNode corpo = (ObjectNode) json.readTree(resposta.andReturn().getResponse().getContentAsString());
        corpo.remove("timestamp");
        return corpo.toString();
    }

    private List<Integer> simultaneos(int quantos, IntFunction<String> email) throws Exception {
        ExecutorService threads = Executors.newFixedThreadPool(quantos);
        try {
            CountDownLatch largada = new CountDownLatch(1);
            List<Future<Integer>> futuros = new ArrayList<>();
            for (int i = 0; i < quantos; i++) {
                String alvo = email.apply(i);
                futuros.add(threads.submit(() -> {
                    largada.await();
                    return tentar(alvo, "senha-errada", IP).andReturn().getResponse().getStatus();
                }));
            }
            largada.countDown();
            List<Integer> respostas = new ArrayList<>();
            for (Future<Integer> futuro : futuros) {
                respostas.add(futuro.get(30, TimeUnit.SECONDS));
            }
            return respostas;
        } finally {
            threads.shutdownNow();
        }
    }
}
