package com.astrovoluntario.integration;

import com.astrovoluntario.config.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base dos testes de integração: PostgreSQL 16 real (Testcontainers), schema criado pelo Flyway
 * e requisições passando pela cadeia de segurança completa, com o filtro JWT real.
 */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class IntegrationTest {

    protected static final String SENHA = "senha-de-teste-1";
    protected static final String CHAVE_JWT = chaveAleatoria();

    // Um contêiner por JVM; o Ryuk do Testcontainers o remove no final.
    protected static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    // Tem precedência sobre variáveis de ambiente e .env: os testes nunca usam o banco local.
    @DynamicPropertySource
    static void propriedades(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("JWT_SECRET_KEY", () -> CHAVE_JWT);
        registry.add("jwt.expiration", () -> "3600000");
        registry.add("ADMIN_EMAIL", () -> "");
        registry.add("ADMIN_PASSWORD", () -> "");
    }

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    protected JwtService jwtService;
    @Autowired
    protected PasswordEncoder passwordEncoder;
    @Autowired
    protected JsonMapper json;

    @BeforeEach
    void limparBanco() {
        jdbc.update("DELETE FROM voluntarios");
        jdbc.update("DELETE FROM users");
        jdbc.update("DELETE FROM tentativas_login");
    }

    private static String chaveAleatoria() {
        byte[] bytes = new byte[48];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    protected long criarConta(String email, String role) {
        return criarConta(email, role, passwordEncoder.encode(SENHA));
    }

    protected long criarConta(String email, String role, String hash) {
        return jdbc.queryForObject(
                "INSERT INTO users (nome, email, senha, role) VALUES ('Conta Teste', ?, ?, ?) RETURNING id",
                Long.class, email, hash, role);
    }

    protected String tokenDe(String email) {
        int versao = jdbc.queryForList("SELECT versao_token FROM users WHERE email = ?", Integer.class, email)
                .stream().findFirst().orElse(0);
        return jwtService.generateToken(email, versao);
    }

    protected ResultActions chamar(HttpMethod metodo, String rota, String token, Object corpo) throws Exception {
        MockHttpServletRequestBuilder req = request(metodo, rota);
        if (token != null) {
            req.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        if (corpo != null) {
            req.contentType(MediaType.APPLICATION_JSON)
                    .content(corpo instanceof String s ? s : json.writeValueAsString(corpo));
        }
        return mvc.perform(req);
    }

    protected ResultActions get(String rota, String token) throws Exception {
        return chamar(HttpMethod.GET, rota, token, null);
    }

    protected ResultActions post(String rota, String token, Object corpo) throws Exception {
        return chamar(HttpMethod.POST, rota, token, corpo);
    }

    protected ResultActions login(String email, String senha) throws Exception {
        return post("/auth/login", null, Map.of("email", email, "senha", senha));
    }

    protected ResultActions registrar(String email, String senha) throws Exception {
        return post("/auth/register", null, cadastro(email, senha));
    }

    protected static Map<String, Object> cadastro(String email, String senha) {
        return Map.of("nome", "Nova Conta", "email", email, "senha", senha);
    }

    /** Formato único de erro: status, error, message e timestamp, e nada de detalhe interno. */
    protected static ResultMatcher erro(int codigo) {
        return resultado -> {
            status().is(codigo).match(resultado);
            jsonPath("$.status").value(codigo).match(resultado);
            jsonPath("$.error").isNotEmpty().match(resultado);
            jsonPath("$.message").isNotEmpty().match(resultado);
            jsonPath("$.timestamp").isNotEmpty().match(resultado);
            jsonPath("$.trace").doesNotExist().match(resultado);
        };
    }
}
