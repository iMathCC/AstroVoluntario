package com.astrovoluntario.integration;

import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Comportamento da API antes do Spring Boot 4 e do Jackson 3, que os clientes já conhecem. */
class CompatibilidadeJsonTest extends IntegrationTest {

    @Test
    void textoDepoisDoJsonContinuaAceitoEDataContinuaIso() throws Exception {
        criarConta("ana@teste.com", "VOLUNTARIO");

        post("/voluntarios/me/perfil", tokenDe("ana@teste.com"), "{\"dataNascimento\":\"1990-05-20\"} extra")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dataNascimento").value("1990-05-20"));
    }

    @Test
    void apiDocsContinuaEmOpenApi30() throws Exception {
        get("/api-docs", null).andExpect(status().isOk()).andExpect(jsonPath("$.openapi").value("3.0.1"));
    }
}
