package com.astrovoluntario.integration;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VersaoTest extends IntegrationTest {

    @Test
    void openApiMostraAVersaoDoPom() throws Exception {
        String corpo = get("/api-docs", null).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String versao = json.readTree(corpo).at("/info/version").asString();

        assertThat(versao).matches("\\d+\\.\\d+\\.\\d+");
        assertThat(Files.readString(Path.of("pom.xml")))
                .contains("<artifactId>astro-voluntario</artifactId>\n\t<version>" + versao + "</version>");
    }
}
