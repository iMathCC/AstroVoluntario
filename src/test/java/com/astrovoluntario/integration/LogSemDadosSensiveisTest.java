package com.astrovoluntario.integration;

import com.astrovoluntario.dto.AuthRequestDTO;
import com.astrovoluntario.dto.AuthResponseDTO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(OutputCaptureExtension.class)
class LogSemDadosSensiveisTest extends IntegrationTest {

    @Test
    void fluxoCompletoNaoRegistraSenhaTokenNemEmail(CapturedOutput log) throws Exception {
        String email = "ana.sigilosa@teste.com";
        String curta = "s3nh@!";
        registrar(email, SENHA);
        registrar(email, SENHA);
        registrar(email, curta);
        login(email, "senha-errada-xyz");
        String token = json.readTree(login(email, SENHA).andReturn().getResponse().getContentAsString()).get("token").asText();
        post("/voluntarios/me/perfil", token, Map.of("nome", "Conta Teste", "email", email, "senha", SENHA));
        get("/voluntarios/me", token);
        get("/users", token);
        get("/users", token + "x");
        post("/auth/logout", token, null).andExpect(status().isNoContent());
        get("/users", token).andExpect(erro(401));
        for (int i = 0; i < 5; i++) {
            login(email, "senha-errada-xyz").andExpect(erro(401));
        }
        login(email, "senha-errada-xyz").andExpect(erro(429));

        assertThat(log.getAll()).contains("Perfil de voluntário criado")
                .doesNotContain(email, SENHA, curta, "senha-errada-xyz", token);
    }

    @Test
    void toStringDosDtosDeLoginNaoExpoeSegredos() {
        assertThat(new AuthRequestDTO("ana@teste.com", "segredo-1").toString()).doesNotContain("segredo-1", "ana@teste.com");
        assertThat(new AuthResponseDTO("tok-123", "ana@teste.com", "Ana").toString()).doesNotContain("tok-123", "ana@teste.com");
    }
}
