package com.astrovoluntario.integration;

import com.astrovoluntario.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@ExtendWith(OutputCaptureExtension.class)
class ErroInesperadoTest extends IntegrationTest {

    private static final String DETALHE = "detalhe-interno-do-banco";

    @MockitoSpyBean
    private UserRepository userRepository;

    @Test
    void falhaNoControllerResponde500ComMensagemFixa(CapturedOutput log) throws Exception {
        criarConta("admin@teste.com", "ADMIN");
        doThrow(new IllegalStateException(DETALHE)).when(userRepository).findAll(any(Pageable.class));

        verificar(get("/users", tokenDe("admin@teste.com")), log);
    }

    @Test
    void falhaDoBancoNoFiltroJwtResponde500ENao401(CapturedOutput log) throws Exception {
        doThrow(new IllegalStateException(DETALHE)).when(userRepository).findByEmail(any());

        verificar(get("/users", tokenDe("admin@teste.com")), log);
    }

    @Test
    void falhaDoBancoNoLoginResponde500ENao401(CapturedOutput log) throws Exception {
        doThrow(new IllegalStateException(DETALHE)).when(userRepository).findByEmail(any());

        verificar(login("ana@teste.com", SENHA), log);
    }

    @Test
    void errosDoProtocoloHttpNaoViram500() throws Exception {
        chamar(HttpMethod.PUT, "/auth/login", null, "{}").andExpect(erro(405));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/auth/login")
                .contentType("text/plain").content("x")).andExpect(erro(415));
    }

    private void verificar(ResultActions resposta, CapturedOutput log) throws Exception {
        String corpo = resposta.andExpect(erro(500)).andReturn().getResponse().getContentAsString();
        assertThat(corpo).doesNotContain(DETALHE).doesNotContain("Exception");
        assertThat(log.getAll()).contains(DETALHE);
    }
}
