package com.astrovoluntario.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PerfilTest extends IntegrationTest {

    private static final String ROTA = "/voluntarios/me/perfil";
    private static final String EMAIL = "ana@teste.com";
    private String token;

    @BeforeEach
    void conta() {
        criarConta(EMAIL, "VOLUNTARIO");
        token = tokenDe(EMAIL);
    }

    @Test
    void criaPerfilSemDadosDaConta() throws Exception {
        post(ROTA, token, Map.of("cidade", "Campina Grande", "habilidades", List.of(1, 2), "causas", List.of(3)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.habilidades.length()").value(2));

        get("/voluntarios/me", token).andExpect(status().isOk())
                .andExpect(jsonPath("$.cidade").value("Campina Grande"))
                .andExpect(jsonPath("$.causas.length()").value(1));
    }

    /** Cliente antigo ainda envia nome, email e senha: o perfil é criado e a conta não muda. */
    @Test
    void camposDaContaEnviadosPorClienteAntigoSaoIgnorados() throws Exception {
        Map<String, Object> antes = jdbc.queryForMap("SELECT * FROM users WHERE email = ?", EMAIL);

        post(ROTA, token, Map.of("nome", "Invasor", "email", "outro@teste.com", "senha", "outra-senha-1", "cidade", "Patos"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Conta Teste"))
                .andExpect(jsonPath("$.email").value(EMAIL));

        assertThat(jdbc.queryForList("SELECT * FROM users")).containsExactly(antes);
        login(EMAIL, SENHA).andExpect(status().isOk());
    }

    @Test
    void perfilJaExistenteResponde409EInexistente404() throws Exception {
        get("/voluntarios/me", token).andExpect(erro(404));
        post(ROTA, token, perfil(Map.of())).andExpect(status().isCreated());
        post(ROTA, token, perfil(Map.of())).andExpect(erro(409));
    }

    @Test
    void idsInexistentesRespondem400DizendoQuais() throws Exception {
        post(ROTA, token, perfil(Map.of("habilidades", List.of(1, 9991, 9992), "causas", List.of(2, 8881))))
                .andExpect(erro(400))
                .andExpect(jsonPath("$.message").value(allOf(
                        containsString("habilidades [9991, 9992]"), containsString("causas [8881]"))));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM voluntarios", Long.class)).isZero();
    }

    @Test
    void idRepetidoContaUmaVez() throws Exception {
        post(ROTA, token, perfil(Map.of("habilidades", List.of(1, 1))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.habilidades.length()").value(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{malformado", "", "{\"dataNascimento\":\"ontem\"}", "{\"habilidades\":[\"abc\"]}", "{\"habilidades\":[null]}",
            "{\"causas\":[null]}", "{\"estado\":\"pb\"}", "{\"telefone\":\"abc\"}",
            "{\"disponibilidade\":\"texto com mais de vinte caracteres\"}", "{\"cidade\":\"a\\u0000b\"}"})
    void corpoInvalidoResponde400(String corpo) throws Exception {
        post(ROTA, token, comConta(corpo)).andExpect(erro(400))
                .andExpect(jsonPath("$.message").value(not(containsString("com.astrovoluntario"))))
                .andExpect(jsonPath("$.message").value(not(containsString("SQL"))));
    }

    @Test
    void cidadeMaiorQueAColunaResponde400() throws Exception {
        post(ROTA, token, perfil(Map.of("cidade", "c".repeat(101)))).andExpect(erro(400));
    }

    /** CVE-2026-89407 do Jackson: o tempo crescia com o quadrado do tamanho do texto. */
    @Test
    void textoLongoEmCampoNumericoNaoPrendeOServidor() {
        String latitude = "1".repeat(40_000) + "x";

        assertTimeout(Duration.ofSeconds(3), () ->
                post(ROTA, token, perfil(Map.of("latitude", latitude))).andExpect(erro(400)));
    }

    private static Map<String, Object> perfil(Map<String, Object> campos) {
        Map<String, Object> corpo = new java.util.HashMap<>(Map.of("nome", "Conta Teste", "email", EMAIL, "senha", SENHA));
        corpo.putAll(campos);
        return corpo;
    }

    /** Preenche os campos que a versão antiga exigia, para o erro testado ser só o do caso. */
    private static String comConta(String corpo) {
        return corpo.endsWith("}")
                ? corpo.replaceFirst("\\{", "{\"nome\":\"Conta Teste\",\"email\":\"" + EMAIL + "\",\"senha\":\"" + SENHA + "\",")
                : corpo;
    }
}
