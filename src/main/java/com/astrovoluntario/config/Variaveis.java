package com.astrovoluntario.config;

import lombok.RequiredArgsConstructor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.PropertySource;
import org.springframework.stereotype.Component;

/**
 * Lê segredos sem resolver placeholders. Com {@code @Value("${...}")}, um valor que contenha "${" seria
 * interpretado, impediria o início e apareceria na mensagem de erro.
 */
@Component("variaveis")
@RequiredArgsConstructor
public class Variaveis {

    private final ConfigurableEnvironment environment;

    public String valorBruto(String nome) {
        for (PropertySource<?> fonte : environment.getPropertySources()) {
            Object valor = fonte.getProperty(nome);
            if (valor != null) {
                return valor.toString();
            }
        }
        return null;
    }
}
