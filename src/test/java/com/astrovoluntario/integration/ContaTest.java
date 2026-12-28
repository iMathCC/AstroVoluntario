package com.astrovoluntario.integration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cadastro e login: credenciais, e-mail sem diferença de maiúsculas e regras de senha. */
class ContaTest extends IntegrationTest {

    @Test
    void loginErradoResponde401ComAMesmaMensagem() throws Exception {
        criarConta("ana@teste.com", "VOLUNTARIO");

        String senhaErrada = mensagem(login("ana@teste.com", "senha-errada").andExpect(erro(401)).andReturn());
        String semConta = mensagem(login("ninguem@teste.com", SENHA).andExpect(erro(401)).andReturn());

        assertThat(senhaErrada).isEqualTo(semConta);
    }

    @Test
    void emailJaCadastradoResponde409() throws Exception {
        criarConta("ana@teste.com", "VOLUNTARIO");
        criarConta("admin@teste.com", "ADMIN");

        registrar("ana@teste.com", SENHA).andExpect(erro(409));
        post("/users", tokenDe("admin@teste.com"), cadastro("ana@teste.com", SENHA)).andExpect(erro(409));
        post("/users/register/admin", tokenDe("admin@teste.com"), cadastro("ana@teste.com", SENHA)).andExpect(erro(409));
    }

    @Test
    void maiusculasNoEmailNaoCriamOutraConta() throws Exception {
        registrar("Ana@Teste.com", SENHA).andExpect(status().isOk()).andExpect(jsonPath("$.email").value("ana@teste.com"));

        registrar("ana@teste.com", SENHA).andExpect(erro(409));
        registrar("ANA@TESTE.COM", SENHA).andExpect(erro(409));
        login("aNa@tEsTe.com", SENHA).andExpect(status().isOk());
        login("ana@teste.com", SENHA).andExpect(status().isOk());
    }

    @Test
    void contaAntigaGravadaComMaiusculasContinuaAcessivel() throws Exception {
        criarConta("Ana@Teste.com", "VOLUNTARIO");

        registrar("ana@teste.com", SENHA).andExpect(erro(409));
        MvcResult resposta = login("ana@teste.com", SENHA).andExpect(status().isOk()).andReturn();
        String token = json.readTree(resposta.getResponse().getContentAsString()).get("token").asText();
        // 404: autenticou, só não tem perfil.
        get("/voluntarios/me", token).andExpect(erro(404));
    }

    @Test
    void contasAntigasQueSoDiferemEmMaiusculasNaoSeMisturam() throws Exception {
        criarConta("Ana@Teste.com", "VOLUNTARIO", passwordEncoder.encode("senha-da-primeira"));
        criarConta("ana@teste.com", "VOLUNTARIO", passwordEncoder.encode("senha-da-segunda"));

        login("Ana@Teste.com", "senha-da-primeira").andExpect(status().isOk()).andExpect(jsonPath("$.email").value("Ana@Teste.com"));
        login("ana@teste.com", "senha-da-segunda").andExpect(status().isOk()).andExpect(jsonPath("$.email").value("ana@teste.com"));
        login("ANA@TESTE.COM", "senha-da-primeira").andExpect(erro(401));
        registrar("ANA@TESTE.COM", SENHA).andExpect(erro(409));
    }

    @Test
    void tokenDeContaRemovidaNaoValeParaOutraComMaiusculasDiferentes() throws Exception {
        criarConta("Ana@Teste.com", "ADMIN");

        get("/users", tokenDe("ana@teste.com")).andExpect(erro(401));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1234567", "áéíóúáé"})
    void cadastroRecusaSenhaComMenosDe8Caracteres(String senha) throws Exception {
        registrar("ana@teste.com", senha).andExpect(erro(400)).andExpect(jsonPath("$.errors.senha").isNotEmpty());
    }

    @Test
    void cadastroMedeOLimiteDaSenhaEmBytes() throws Exception {
        registrar("a@teste.com", "x".repeat(73)).andExpect(erro(400)).andExpect(jsonPath("$.errors.senha").isNotEmpty());
        // 37 caracteres, 74 bytes em UTF-8
        registrar("b@teste.com", "é".repeat(37)).andExpect(erro(400)).andExpect(jsonPath("$.errors.senha").isNotEmpty());

        registrar("c@teste.com", "x".repeat(72)).andExpect(status().isOk());
        registrar("d@teste.com", "é".repeat(36)).andExpect(status().isOk());
        registrar("e@teste.com", "12345678").andExpect(status().isOk());
        login("d@teste.com", "é".repeat(36)).andExpect(status().isOk());
    }

    @Test
    void loginDeContaAntigaContinuaFuncionando() throws Exception {
        criarConta("curta@teste.com", "VOLUNTARIO", passwordEncoder.encode("123456"));
        // Versões antigas do BCrypt truncavam em 72 bytes sem avisar.
        criarConta("longa@teste.com", "VOLUNTARIO", passwordEncoder.encode("x".repeat(72)));

        login("curta@teste.com", "123456").andExpect(status().isOk());
        login("longa@teste.com", "x".repeat(80)).andExpect(status().isOk());
    }

    @Test
    void emailMaiorQueAColunaResponde400() throws Exception {
        String dominio = ("d".repeat(60) + ".").repeat(4) + "com";
        registrar("a".repeat(60) + "@" + dominio, SENHA).andExpect(erro(400));
    }

    private String mensagem(MvcResult resposta) throws Exception {
        return json.readTree(resposta.getResponse().getContentAsString()).get("message").asText();
    }
}
