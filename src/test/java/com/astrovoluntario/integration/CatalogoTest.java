package com.astrovoluntario.integration;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CatalogoTest extends IntegrationTest {

    @ParameterizedTest
    @ValueSource(strings = {"causas", "habilidades"})
    void listaIdENomeEmOrdemEstavel(String tabela) throws Exception {
        criarConta("ana@teste.com", "VOLUNTARIO");
        List<String> esperado = jdbc.queryForList("SELECT id || ':' || nome FROM " + tabela + " ORDER BY nome", String.class);

        // Regravar uma linha muda a ordem física da tabela, mas não a resposta
        jdbc.update("UPDATE " + tabela + " SET nome = nome WHERE id = 1");
        String corpo = get("/" + tabela, tokenDe("ana@teste.com")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode itens = json.readTree(corpo);
        assertThat(StreamSupport.stream(itens.spliterator(), false)
                .map(i -> i.get("id").asLong() + ":" + i.get("nome").asString())).hasSize(10).isEqualTo(esperado);
        assertThat(itens.get(0).propertyNames()).containsExactlyInAnyOrder("id", "nome");
    }
}
