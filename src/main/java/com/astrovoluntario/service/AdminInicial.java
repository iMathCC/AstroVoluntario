package com.astrovoluntario.service;

import com.astrovoluntario.dto.UserRequestDTO;
import com.astrovoluntario.entity.Papel;
import com.astrovoluntario.exception.EmailJaCadastradoException;
import com.astrovoluntario.repository.UserRepository;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.PropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.stream.Collectors;

/**
 * Cria o primeiro ADMIN a partir de ADMIN_EMAIL e ADMIN_PASSWORD, antes de o servidor aceitar requisições.
 * As mensagens nunca incluem os valores recebidos.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AdminInicial implements SmartInitializingSingleton {

    private static final long TRAVA = 5_041_990_301L;

    private final ConfigurableEnvironment environment;
    private final UserRepository userRepository;
    private final UserService userService;
    private final Validator validator;
    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transacao;

    @Override
    public void afterSingletonsInstantiated() {
        garantir(valorBruto("ADMIN_EMAIL"), valorBruto("ADMIN_PASSWORD"));
    }

    void garantir(String email, String senha) {
        boolean temEmail = email != null && !email.isEmpty();
        boolean temSenha = senha != null && !senha.isEmpty();

        if (temEmail != temSenha) {
            throw new IllegalStateException("Defina ADMIN_EMAIL e ADMIN_PASSWORD juntas, ou nenhuma das duas. Falta "
                    + (temEmail ? "ADMIN_PASSWORD." : "ADMIN_EMAIL."));
        }
        if (!temEmail) {
            if (!userRepository.existsByRole(Papel.ADMIN)) {
                log.warn("Nenhum ADMIN cadastrado. Para criar o primeiro, defina ADMIN_EMAIL e ADMIN_PASSWORD "
                        + "e reinicie a aplicação.");
            }
            return;
        }

        UserRequestDTO conta = new UserRequestDTO("Administrador", email, senha);
        validar(conta);
        transacao.executeWithoutResult(status -> criarSeNaoHouver(conta));
    }

    private void criarSeNaoHouver(UserRequestDTO conta) {
        // Outra instância iniciando ao mesmo tempo espera aqui e depois encontra o ADMIN já criado
        jdbcTemplate.execute("SELECT pg_advisory_xact_lock(" + TRAVA + ")");
        if (userRepository.existsByRole(Papel.ADMIN)) {
            return;
        }
        try {
            log.info("Primeiro ADMIN criado, id={}", userService.criarConta(conta, Papel.ADMIN).getId());
        } catch (EmailJaCadastradoException e) {
            throw new IllegalStateException("ADMIN_EMAIL já pertence a uma conta que não é ADMIN, e ela não será "
                    + "promovida. Use outro email para o primeiro ADMIN.");
        }
    }

    private void validar(UserRequestDTO conta) {
        String erros = validator.validate(conta).stream()
                .map(v -> (v.getPropertyPath().toString().equals("senha") ? "ADMIN_PASSWORD: " : "ADMIN_EMAIL: ")
                        + v.getMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        if (!erros.isEmpty()) {
            throw new IllegalStateException("Valor inválido para o primeiro ADMIN. " + erros);
        }
    }

    // Sem resolver placeholders: uma senha com "${" seria interpretada e apareceria na mensagem de erro do Spring
    private String valorBruto(String nome) {
        for (PropertySource<?> fonte : environment.getPropertySources()) {
            Object valor = fonte.getProperty(nome);
            if (valor != null) {
                return valor.toString();
            }
        }
        return null;
    }
}
