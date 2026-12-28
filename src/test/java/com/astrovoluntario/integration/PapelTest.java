package com.astrovoluntario.integration;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PapelTest extends IntegrationTest {

    @Test
    void adminCriaOngComAsRegrasDoCadastro() throws Exception {
        criarConta("admin@teste.com", "ADMIN");
        String admin = tokenDe("admin@teste.com");

        post("/users/register/ong", admin, cadastro("Ong@teste.com", SENHA)).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ong@teste.com"));
        assertThat(papelDe("ong@teste.com")).isEqualTo("ONG");
        login("ong@teste.com", SENHA).andExpect(status().isOk());

        post("/users/register/ong", admin, cadastro("ong@teste.com", SENHA)).andExpect(erro(409));
        post("/users/register/ong", admin, cadastro("outra@teste.com", "curta")).andExpect(erro(400));
        post("/users/register/ong", admin, cadastro("outra@teste.com", "x".repeat(73))).andExpect(erro(400));
    }

    @Test
    void cadastroPublicoIgnoraOPapelEnviado() throws Exception {
        for (String papel : new String[]{"ADMIN", "ONG"}) {
            String email = papel.toLowerCase() + "@teste.com";
            post("/auth/register", null, Map.of("nome", "Nova Conta", "email", email, "senha", SENHA,
                    "role", papel, "papel", papel)).andExpect(status().isOk());
            assertThat(papelDe(email)).isEqualTo("VOLUNTARIO");
        }
    }

    @Test
    void bancoRecusaPapelDesconhecido() {
        assertThatThrownBy(() -> criarConta("ana@teste.com", "USER"))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("ck_users_role");
    }

    private String papelDe(String email) {
        return jdbc.queryForObject("SELECT role FROM users WHERE email = ?", String.class, email);
    }
}
