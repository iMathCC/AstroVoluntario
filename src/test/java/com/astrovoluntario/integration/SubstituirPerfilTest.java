package com.astrovoluntario.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SubstituirPerfilTest extends IntegrationTest {

    private static final String ROTA = "/voluntarios/me/perfil";
    private static final Map<String, Object> COMPLETO = Map.of("dataNascimento", "1990-05-20",
            "telefone", "(83) 99999-1234", "cidade", "Patos", "estado", "PB", "latitude", -7.02, "longitude", -37.28,
            "disponibilidade", "Noite", "habilidades", List.of(1, 2), "causas", List.of(3));
    private String ana;

    @BeforeEach
    void contas() {
        criarConta("ana@teste.com", "VOLUNTARIO");
        criarConta("bia@teste.com", "VOLUNTARIO");
        ana = tokenDe("ana@teste.com");
    }

    @Test
    void substituiTudoEApagaOQueNaoVeio() throws Exception {
        post(ROTA, ana, COMPLETO).andExpect(status().isCreated());
        Long id = jdbc.queryForObject("SELECT id FROM voluntarios", Long.class);

        put(ana, Map.of("cidade", "Sousa", "habilidades", List.of(2, 5))).andExpect(status().isOk());

        String esperado = """
                {"id":%d,"nome":"Conta Teste","email":"ana@teste.com","dataNascimento":null,"telefone":null,
                "cidade":"Sousa","estado":null,"latitude":null,"longitude":null,"disponibilidade":null,
                "habilidades":["Python","Marketing Digital"],"causas":[]}""".formatted(id);
        assertThat(json.readTree(get("/voluntarios/me", ana).andReturn().getResponse().getContentAsString()))
                .isEqualTo(json.readTree(esperado));
    }

    @Test
    void semPerfilResponde404ENaoCria() throws Exception {
        put(ana, COMPLETO).andExpect(erro(404));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM voluntarios", Long.class)).isZero();
    }

    @Test
    void nuncaAlteraAContaNemOPerfilDeOutraPessoa() throws Exception {
        post(ROTA, ana, COMPLETO).andExpect(status().isCreated());
        post(ROTA, tokenDe("bia@teste.com"), COMPLETO).andExpect(status().isCreated());
        Long idBia = jdbc.queryForObject("SELECT v.id FROM voluntarios v JOIN users u ON u.id = v.user_id "
                + "WHERE u.email = 'bia@teste.com'", Long.class);
        List<Map<String, Object>> contas = jdbc.queryForList("SELECT * FROM users ORDER BY id");
        Map<String, Object> bia = jdbc.queryForMap("SELECT * FROM voluntarios WHERE id = ?", idBia);

        put(ana, Map.of("id", idBia, "userId", idBia, "user", Map.of("id", idBia, "email", "bia@teste.com"),
                "nome", "Invasora", "email", "outra@teste.com", "senha", "outra-senha-1", "role", "ADMIN",
                "cidade", "Sousa")).andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("Conta Teste"));

        assertThat(jdbc.queryForList("SELECT * FROM users ORDER BY id")).isEqualTo(contas);
        assertThat(jdbc.queryForMap("SELECT * FROM voluntarios WHERE id = ?", idBia)).isEqualTo(bia);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM voluntario_habilidades WHERE voluntario_id = ?",
                Long.class, idBia)).isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{malformado", "{\"estado\":\"pb\"}", "{\"telefone\":\"abc\"}", "{\"habilidades\":[null]}",
            "{\"dataNascimento\":\"2990-01-01\"}", "{\"disponibilidade\":\"texto com mais de vinte caracteres\"}"})
    void mesmasValidacoesDoPost(String corpo) throws Exception {
        post(ROTA, ana, COMPLETO).andExpect(status().isCreated());
        put(ana, corpo).andExpect(erro(400));
        get("/voluntarios/me", ana).andExpect(jsonPath("$.cidade").value("Patos"));
    }

    @Test
    void idsInexistentesRespondem400ENadaMuda() throws Exception {
        post(ROTA, ana, COMPLETO).andExpect(status().isCreated());
        put(ana, Map.of("cidade", "Sousa", "causas", List.of(1, 999))).andExpect(erro(400))
                .andExpect(jsonPath("$.message").value(containsString("causas [999]")));
        get("/voluntarios/me", ana).andExpect(jsonPath("$.cidade").value("Patos"))
                .andExpect(jsonPath("$.causas.length()").value(1));
    }

    @ParameterizedTest
    @CsvSource({"90.0001, 0, latitude", "-90.0001, 0, latitude", "0, 180.0001, longitude", "0, -180.0001, longitude",
            "'\"NaN\"', 0, latitude", "0, '\"NaN\"', longitude", "'\"Infinity\"', 0, latitude", "0, '\"-Infinity\"', longitude",
            "1e999, 0, latitude", "null, 10, latitude", "10, null, longitude"})
    void coordenadasInvalidasRespondem400NoPostENoPut(String latitude, String longitude, String campo) throws Exception {
        String corpo = "{\"latitude\":" + latitude + ",\"longitude\":" + longitude + "}";
        post(ROTA, ana, corpo).andExpect(erro(400)).andExpect(jsonPath("$.errors." + campo).isNotEmpty());
        post(ROTA, ana, COMPLETO).andExpect(status().isCreated());
        put(ana, corpo).andExpect(erro(400)).andExpect(jsonPath("$.errors." + campo).isNotEmpty());
    }

    @ParameterizedTest
    @CsvSource({"90, 180", "-90, -180", "0, 0", "null, null"})
    void coordenadasNoLimiteSaoAceitas(String latitude, String longitude) throws Exception {
        post(ROTA, ana, "{\"latitude\":" + latitude + ",\"longitude\":" + longitude + "}").andExpect(status().isCreated());
    }

    private ResultActions put(String token, Object corpo) throws Exception {
        return chamar(HttpMethod.PUT, ROTA, token, corpo);
    }
}
