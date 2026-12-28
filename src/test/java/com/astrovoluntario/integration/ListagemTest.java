package com.astrovoluntario.integration;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ListagemTest extends IntegrationTest {

    @Autowired
    private EntityManagerFactory emf;
    private String admin;
    private String ong;

    @BeforeEach
    void contas() {
        criarConta("admin@teste.com", "ADMIN");
        criarConta("ong@teste.com", "ONG");
        admin = tokenDe("admin@teste.com");
        ong = tokenDe("ong@teste.com");
    }

    /** Compara o JSON inteiro: qualquer campo a mais, conhecido ou não, falha. */
    @Test
    void ongRecebeSoOResumo() throws Exception {
        long id = criarVoluntario(1);

        assertThat(corpo("/voluntarios", ong)).isEqualTo(json.readTree("""
                {"itens":[{"id":%d,"nome":"Conta Teste","cidade":"Campina Grande","estado":"PB",
                "disponibilidade":"Noite","causas":["Meio Ambiente","Saúde"],"habilidades":["Java","Python"]}],
                "pagina":0,"tamanho":20,"total":1}""".formatted(id)));
        assertThat(corpo("/voluntarios", ong).toString())
                .doesNotContain("vol1@teste.com", "99999", "1990", "-7.23", "-35.88");
    }

    @Test
    void adminContinuaVendoTudo() throws Exception {
        long id = criarVoluntario(1);

        assertThat(corpo("/voluntarios", admin)).isEqualTo(json.readTree("""
                {"itens":[{"id":%d,"nome":"Conta Teste","email":"vol1@teste.com","dataNascimento":"1990-05-20",
                "telefone":"(83) 99999-1234","cidade":"Campina Grande","estado":"PB","latitude":-7.23,"longitude":-35.88,
                "disponibilidade":"Noite","habilidades":["Java","Python"],"causas":["Meio Ambiente","Saúde"]}],
                "pagina":0,"tamanho":20,"total":1}""".formatted(id)));
    }

    @ParameterizedTest
    @CsvSource({"/voluntarios, 25", "/users, 27"})
    void paginasNaoRepetemNemPulamItens(String rota, int total) throws Exception {
        for (int i = 0; i < 25; i++) {
            criarVoluntario(i);
        }
        // Regravar linhas muda a ordem física das tabelas
        jdbc.update("UPDATE voluntarios SET cidade = 'Patos' WHERE id % 3 = 0");
        jdbc.update("UPDATE users SET nome = 'Outra' WHERE id % 3 = 0");

        List<Long> ids = new ArrayList<>();
        for (int pagina = 0; pagina < 4; pagina++) {
            JsonNode resposta = corpo(rota + "?page=" + pagina + "&size=10", admin);
            assertThat(resposta.propertyNames()).containsExactlyInAnyOrder("itens", "pagina", "tamanho", "total");
            assertThat(resposta.get("pagina").asInt()).isEqualTo(pagina);
            assertThat(resposta.get("tamanho").asInt()).isEqualTo(10);
            assertThat(resposta.get("total").asInt()).isEqualTo(total);
            resposta.get("itens").forEach(item -> ids.add(item.get("id").asLong()));
        }
        assertThat(ids).hasSize(total).doesNotHaveDuplicates().isSorted();
        assertThat(corpo(rota, admin).get("itens").size()).isEqualTo(20);
    }

    @ParameterizedTest
    @CsvSource({"size=101, size", "size=0, size", "size=-1, size", "page=-1, page", "page=2147483647, page"})
    void paginacaoForaDoLimiteResponde400(String parametros, String campo) throws Exception {
        for (String rota : List.of("/users", "/voluntarios")) {
            get(rota + "?" + parametros, admin).andExpect(erro(400)).andExpect(jsonPath("$.errors." + campo).isNotEmpty());
        }
    }

    @ParameterizedTest
    @CsvSource({"page=abc", "size=1.5", "size=99999999999"})
    void paginacaoQueNaoENumeroResponde400(String parametros) throws Exception {
        get("/users?" + parametros, admin).andExpect(erro(400));
        get("/voluntarios?page=20000000&size=100", admin).andExpect(status().isOk());
    }

    @Test
    void quantidadeDeConsultasNaoDependeDoTamanhoDaPagina() throws Exception {
        for (int i = 0; i < 101; i++) {
            criarVoluntario(i);
        }
        // conta do token, conta em listar(), página, total, causas e habilidades
        assertThat(consultas("/voluntarios?size=2", ong)).isEqualTo(consultas("/voluntarios?size=100", ong)).isLessThanOrEqualTo(6);
        assertThat(consultas("/voluntarios?size=2", admin)).isEqualTo(consultas("/voluntarios?size=100", admin)).isLessThanOrEqualTo(6);
        // conta do token, página e total
        assertThat(consultas("/users?size=2", admin)).isEqualTo(consultas("/users?size=100", admin)).isLessThanOrEqualTo(3);
    }

    private long consultas(String rota, String token) throws Exception {
        Statistics estatisticas = emf.unwrap(SessionFactory.class).getStatistics();
        estatisticas.setStatisticsEnabled(true);
        try {
            estatisticas.clear();
            get(rota, token).andExpect(status().isOk());
            return estatisticas.getPrepareStatementCount();
        } finally {
            estatisticas.setStatisticsEnabled(false);
        }
    }

    private JsonNode corpo(String rota, String token) throws Exception {
        return json.readTree(get(rota, token).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }

    private long criarVoluntario(int numero) {
        long conta = criarConta("vol" + numero + "@teste.com", "VOLUNTARIO", "hash");
        Long id = jdbc.queryForObject("""
                INSERT INTO voluntarios (user_id, data_nascimento, telefone, cidade, estado, latitude, longitude, disponibilidade)
                VALUES (?, '1990-05-20', '(83) 99999-1234', 'Campina Grande', 'PB', -7.23, -35.88, 'Noite') RETURNING id""",
                Long.class, conta);
        jdbc.update("INSERT INTO voluntario_habilidades VALUES (?, 2), (?, 1)", id, id);
        jdbc.update("INSERT INTO voluntario_causas VALUES (?, 3), (?, 1)", id, id);
        return id;
    }
}
