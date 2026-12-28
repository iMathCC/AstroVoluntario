package com.astrovoluntario.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LogoutTest extends IntegrationTest {

    private static final String ANA = "ana@teste.com";
    private static final String BIA = "bia@teste.com";

    @BeforeEach
    void contas() {
        criarConta(ANA, "VOLUNTARIO");
        criarConta(BIA, "VOLUNTARIO");
    }

    @Test
    void encerraTodasAsSessoesDaContaEUmNovoLoginFunciona() throws Exception {
        String celular = entrar(ANA);
        String computador = entrar(ANA);
        get("/causas", celular).andExpect(status().isOk());

        post("/auth/logout", celular, null).andExpect(status().isNoContent()).andExpect(content().string(""));

        get("/causas", celular).andExpect(erro(401));
        get("/causas", computador).andExpect(erro(401));
        post("/auth/logout", celular, null).andExpect(erro(401));
        get("/causas", entrar(ANA)).andExpect(status().isOk());
    }

    @Test
    void naoAfetaOutraConta() throws Exception {
        String bia = entrar(BIA);

        post("/auth/logout", entrar(ANA), null).andExpect(status().isNoContent());

        get("/causas", bia).andExpect(status().isOk());
    }

    @Test
    void salvarOPerfilNaoDesfazOLogout() throws Exception {
        String antigo = entrar(ANA);
        post("/auth/logout", antigo, null).andExpect(status().isNoContent());

        post("/voluntarios/me/perfil", entrar(ANA), "{}").andExpect(status().isCreated());

        get("/causas", antigo).andExpect(erro(401));
    }

    private String entrar(String email) throws Exception {
        String corpo = login(email, SENHA).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = json.readTree(corpo).get("token").asString();
        assertThat(token).isNotBlank();
        return token;
    }
}
